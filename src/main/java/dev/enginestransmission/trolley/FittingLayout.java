package dev.enginestransmission.trolley;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FittingLayout {
    public static final double Y = 8.0;
    public final List<FittingLayout.Cell> cells;
    public final List<FittingLayout.Contact> contacts;
    public final List<FittingLayout.Rail> rails;
    private static final FittingLayout.Cell FIRST = new FittingLayout.Cell(0, 0);
    private final Map<FittingLayout.Cell, List<FittingLayout.Contact>> byCell = new HashMap<>();
    private final Map<Integer, FittingLayout> turned = new ConcurrentHashMap<>();
    private final Map<FittingLayout.Cell, Map<Integer, VoxelShape>> shapes = new ConcurrentHashMap<>();
    /** Its wires may run any way, not only along the cells. */
    private final boolean free;
    public static final int CROSSING_SIZES = 3;
    private static final Map<Integer, FittingLayout> CROSSINGS = new HashMap<>();
    private static final Map<Integer, Map<SwitchBlock.Kind, FittingLayout>> SWITCHES = new HashMap<>();
    private static final Map<Integer, FittingLayout> CURVES = new HashMap<>();
    /** Pieces of a bent wire: so many degrees each, but not shorter than so many blocks, as a head has to pass few of them in a tick. */
    private static final double BEND_ANGLE = 3.75;
    private static final double BEND_PIECE = 0.5;
    /** A shorter piece of wire than this, blocks, needs no block of its own. */
    private static final double GRAZE = 0.3;

    private FittingLayout(List<FittingLayout.Cell> cells, List<FittingLayout.Contact> contacts, List<FittingLayout.Rail> rails) {
        this.cells = List.copyOf(cells);
        this.contacts = List.copyOf(contacts);
        this.rails = List.copyOf(rails);
        this.free = true;

        for (FittingLayout.Contact c : contacts) {
            this.byCell.computeIfAbsent(c.cell, k -> new ArrayList<>()).add(c);
        }
    }

    private FittingLayout(List<FittingLayout.Cell> cells, List<FittingLayout.Contact> contacts, int[][] rails, double gap) {
        this.cells = List.copyOf(cells);
        this.contacts = List.copyOf(contacts);
        this.free = false;

        for (FittingLayout.Contact c : contacts) {
            this.byCell.computeIfAbsent(c.cell, k -> new ArrayList<>()).add(c);
        }

        List<FittingLayout.Rail> out = new ArrayList<>();

        for (int[] r : rails) {
            double from = 1.0;
            double to = 0.0;
            FittingLayout.Contact a = contacts.get(r[0]);
            FittingLayout.Contact b = contacts.get(r[1]);
            double length = Math.hypot(b.x - a.x, b.z - a.z);

            for (int[] o : rails) {
                if (o[3] != r[3]) {
                    double t = meets(a, b, contacts.get(o[0]), contacts.get(o[1]));
                    if (!Double.isNaN(t)) {
                        from = Math.min(from, t - gap / length);
                        to = Math.max(to, t + gap / length);
                    }
                }
            }

            out.add(from > to ? new FittingLayout.Rail(r[0], r[1], r[2], 0.0, 0.0, List.of()) : new FittingLayout.Rail(r[0], r[1], r[2], from, to, List.of()));
        }

        this.rails = List.copyOf(out);
    }

    private static double meets(FittingLayout.Contact a, FittingLayout.Contact b, FittingLayout.Contact c, FittingLayout.Contact d) {
        double rx = b.x - a.x;
        double rz = b.z - a.z;
        double sx = d.x - c.x;
        double sz = d.z - c.z;
        double q = rx * sz - rz * sx;
        if (Math.abs(q) < 1.0E-6) {
            return Double.NaN;
        }

        double t = ((c.x - a.x) * sz - (c.z - a.z) * sx) / q;
        double u = ((c.x - a.x) * rz - (c.z - a.z) * rx) / q;
        return !(t < 0.0) && !(t > 1.0) && !(u < 0.0) && !(u > 1.0) ? t : Double.NaN;
    }

    public List<FittingLayout.Contact> contacts(FittingLayout.Cell cell) {
        return this.byCell.getOrDefault(cell, List.of());
    }

    /** How far its wires reach from the middle of the first cell, blocks. */
    public double reach() {
        double far = 0.0;

        for (FittingLayout.Rail r : this.rails) {
            for (Vec3 p : this.path(r)) {
                far = Math.max(far, Math.hypot(p.x - 0.5, p.z - 0.5));
            }
        }

        return far;
    }

    /** All points of a rail from one end to the other, blocks. */
    public List<Vec3> path(FittingLayout.Rail r) {
        List<Vec3> out = new ArrayList<>();
        out.add(this.contacts.get(r.from).point());
        out.addAll(r.bends);
        out.add(this.contacts.get(r.to).point());
        return out;
    }

    /** The shape of a cell in a fitting that looks so many quarter turns from the north. */
    VoxelShape shape(FittingLayout.Cell cell, int turns) {
        return this.shapes.computeIfAbsent(cell, c -> new ConcurrentHashMap<>()).computeIfAbsent(turns, t -> {
            double[] x = this.across(cell);
            if (x == null) {
                x = new double[]{5.0, 11.0, 0.0, 16.0};
            }

            Frame f = new Frame(BlockPos.ZERO, t, null);
            Vec3 a = f.block(new Vec3(x[0], 0.0, x[2]).scale(0.0625)).scale(16.0);
            Vec3 b = f.block(new Vec3(x[1], 0.0, x[3]).scale(0.0625)).scale(16.0);
            return Block.box(Math.min(a.x, b.x), 6.5, Math.min(a.z, b.z), Math.max(a.x, b.x), 12.0, Math.max(a.z, b.z));
        });
    }

    /** What the wires take up of a cell, 1/16 of a block: x from, x to, z from, z to; null = next to nothing. */
    private double[] across(FittingLayout.Cell cell) {
        if (this.free) {
            return this.acrossFree(cell);
        }

        double from = 1.0E9;
        double to = -1.0E9;
        double z0 = cell.z * 16;
        double z1 = z0 + 16.0;

        for (FittingLayout.Rail r : this.rails) {
            FittingLayout.Contact a = this.contacts.get(r.from);
            FittingLayout.Contact b = this.contacts.get(r.to);

            for (int i = 0; i <= 64; i++) {
                double x = a.x + (b.x - a.x) * i / 64.0;
                double z = a.z + (b.z - a.z) * i / 64.0;
                if (!(z < z0 - 0.01) && !(z > z1 + 0.01)) {
                    from = Math.min(from, x);
                    to = Math.max(to, x);
                }
            }
        }

        from = Math.max(0.0, from - cell.x * 16 - 3.0);
        to = Math.min(16.0, to - cell.x * 16 + 3.0);
        return to - from < 1.0 ? null : new double[]{from, to, 0.0, 16.0};
    }

    private double[] acrossFree(FittingLayout.Cell cell) {
        double[] out = new double[]{16.0, 0.0, 16.0, 0.0};

        for (FittingLayout.Rail r : this.rails) {
            List<Vec3> path = this.path(r);

            for (int i = 1; i < path.size(); i++) {
                int n = (int)Math.ceil(path.get(i).distanceTo(path.get(i - 1)) * 8.0);

                for (int k = 0; k <= n; k++) {
                    Vec3 p = path.get(i - 1).lerp(path.get(i), (double)k / n);
                    double x = p.x * 16.0 - cell.x * 16;
                    double z = p.z * 16.0 - cell.z * 16;
                    if (x > -0.01 && x < 16.01 && z > -0.01 && z < 16.01) {
                        out[0] = Math.min(out[0], Math.max(0.0, x - 3.0));
                        out[1] = Math.max(out[1], Math.min(16.0, x + 3.0));
                        out[2] = Math.min(out[2], Math.max(0.0, z - 3.0));
                        out[3] = Math.max(out[3], Math.min(16.0, z + 3.0));
                    }
                }
            }
        }

        return out[1] - out[0] < 1.0 || out[3] - out[2] < 1.0 ? null : out;
    }

    /**
     * A bend of so many degrees with a radius of size - 0.5 blocks: in at the south side of the first cell. One that does not end along the
     * blocks gets short straight ends, so that a fitting turned by as much and put at its end meets its contacts exactly.
     */
    public static synchronized FittingLayout ofCurve(int angle, int size, boolean right) {
        return CURVES.computeIfAbsent(angle * 1000 + size * 2 + (right ? 1 : 0), k -> {
            double turn = Math.toRadians(angle);
            double radius = size - 0.5;
            double before = 0.0;
            double after = 0.0;
            if (angle % 90 != 0) {
                double aside = radius * (1.0 - Math.cos(turn)) + 0.5 * Math.sin(turn);
                after = (Math.ceil(aside - 1.0E-9) - aside) / Math.sin(turn);
                double ahead = radius * Math.sin(turn) + (after + 0.5) * Math.cos(turn) - 0.5;
                before = Math.ceil(ahead - 1.0E-9) - ahead;
            }

            int side = right ? 1 : -1;
            int pieces = Math.max(2, Math.min((int)Math.ceil(angle / BEND_ANGLE), (int)Math.ceil(radius * turn / BEND_PIECE)));
            Vec3 on = new Vec3(side * Math.sin(turn), 0.0, -Math.cos(turn)).scale(after);
            List<List<Vec3>> wires = new ArrayList<>();

            for (int wire = 0; wire < 2; wire++) {
                double off = wire == 0 ? -0.25 : 0.25;
                List<Vec3> path = new ArrayList<>(List.of(new Vec3(0.5 + off, 0.5, 1.0)));

                for (int i = before > 0.05 ? 0 : 1; i <= (after > 0.05 ? pieces : pieces - 1); i++) {
                    path.add(onArc(radius, side, before, off, turn * i / pieces));
                }

                path.add(onArc(radius, side, before, off, turn).add(on));
                wires.add(path);
            }

            List<FittingLayout.Cell> cells = under(wires);
            List<FittingLayout.Contact> c = new ArrayList<>();
            List<FittingLayout.Rail> rails = new ArrayList<>();
            FittingLayout.Cell last = nearest(cells, inward(wires.get(0), false).lerp(inward(wires.get(1), false), 0.5));

            for (int end = 0; end < 2; end++) {
                for (int wire = 0; wire < 2; wire++) {
                    Vec3 p = wires.get(wire).get(end == 0 ? 0 : wires.get(wire).size() - 1);
                    c.add(new FittingLayout.Contact(end == 0 ? FIRST : last, wire, p.x * 16.0, p.z * 16.0, "curve." + (end == 0 ? "start" : "end") + wire));
                }
            }

            for (int wire = 0; wire < 2; wire++) {
                rails.add(new FittingLayout.Rail(wire, 2 + wire, -1, 0.0, 0.0, List.copyOf(wires.get(wire).subList(1, wires.get(wire).size() - 1))));
            }

            return new FittingLayout(cells, c, rails);
        });
    }

    /** A point of the arc after a turn by this angle, so far to the right of the middle between the wires. */
    private static Vec3 onArc(double radius, int side, double before, double off, double angle) {
        return new Vec3(
            0.5 + side * radius * (1.0 - Math.cos(angle)) + off * Math.cos(angle),
            0.5,
            1.0 - before - radius * Math.sin(angle) + off * side * Math.sin(angle)
        );
    }

    /** The same fitting turned clockwise by so many degrees about the middle of its first cell. */
    public FittingLayout turned(int degrees) {
        return degrees == 0 ? this : this.turned.computeIfAbsent(degrees, d -> {
            List<List<Vec3>> wires = new ArrayList<>();

            for (FittingLayout.Rail r : this.rails) {
                wires.add(this.path(r).stream().map(p -> turn(p, d)).toList());
            }

            List<FittingLayout.Cell> cells = under(wires);
            List<FittingLayout.Contact> c = new ArrayList<>();
            List<FittingLayout.Rail> out = new ArrayList<>();

            for (int i = 0; i < this.contacts.size(); i++) {
                FittingLayout.Contact was = this.contacts.get(i);
                FittingLayout.Cell cell = FIRST;

                for (int k = 0; k < this.rails.size() && !was.cell.equals(FIRST); k++) {
                    if (this.rails.get(k).from == i || this.rails.get(k).to == i) {
                        cell = nearest(cells, inward(wires.get(k), this.rails.get(k).from == i));
                    }
                }

                // Turned ends may share a cell, so here every contact has a number of its own.
                Vec3 p = turn(was.point(), d);
                c.add(new FittingLayout.Contact(cell, i, p.x * 16.0, p.z * 16.0, was.name));
            }

            for (int k = 0; k < wires.size(); k++) {
                FittingLayout.Rail r = this.rails.get(k);
                out.add(new FittingLayout.Rail(r.from, r.to, r.way, r.dead0, r.dead1, wires.get(k).subList(1, wires.get(k).size() - 1)));
            }

            return new FittingLayout(cells, c, out);
        });
    }

    public static Vec3 turn(Vec3 p, double degrees) {
        double a = Math.toRadians(degrees);
        double x = p.x - 0.5;
        double z = p.z - 0.5;
        return new Vec3(0.5 + x * Math.cos(a) - z * Math.sin(a), p.y, 0.5 + x * Math.sin(a) + z * Math.cos(a));
    }

    /** The cells that hold a fair piece of the wires, the first cell always. One that a wire only grazes needs no block of its own. */
    private static List<FittingLayout.Cell> under(List<List<Vec3>> wires) {
        Map<FittingLayout.Cell, Double> seen = new LinkedHashMap<>();
        seen.put(FIRST, 1.0);

        for (List<Vec3> path : wires) {
            for (int i = 1; i < path.size(); i++) {
                double length = path.get(i).distanceTo(path.get(i - 1));
                int n = (int)Math.ceil(length / 0.02);

                for (int k = 0; k < n; k++) {
                    Vec3 p = path.get(i - 1).lerp(path.get(i), (k + 0.5) / n);
                    seen.merge(new FittingLayout.Cell((int)Math.floor(p.x), (int)Math.floor(p.z)), length / n, Double::sum);
                }
            }
        }

        return seen.entrySet().stream().filter(e -> e.getValue() > GRAZE).map(Map.Entry::getKey).toList();
    }

    /** A little way into the fitting from the end of this wire. */
    private static Vec3 inward(List<Vec3> path, boolean start) {
        Vec3 end = path.get(start ? 0 : path.size() - 1);
        Vec3 next = path.get(start ? 1 : path.size() - 2);
        return end.add(next.subtract(end).normalize().scale(0.35));
    }

    public static FittingLayout.Cell nearest(Collection<FittingLayout.Cell> cells, Vec3 p) {
        return Collections.min(cells, Comparator.comparingDouble(c -> Math.pow(p.x - c.x - 0.5, 2.0) + Math.pow(p.z - c.z - 0.5, 2.0)));
    }
    public static synchronized FittingLayout ofCrossing(int size, int turn) {
        return CROSSINGS.computeIfAbsent(
            size * 3 + turn,
            k -> {
                List<FittingLayout.Cell> cells = new ArrayList<>(
                    List.of(new FittingLayout.Cell(0, 0), new FittingLayout.Cell(0, 1), new FittingLayout.Cell(0, -1))
                );

                for (int i = 2; i <= size; i++) {
                    cells.addAll(List.of(new FittingLayout.Cell(0, i), new FittingLayout.Cell(0, -i)));
                }

                if (turn == 0) {
                    for (int i = 1; i < size; i++) {
                        cells.addAll(List.of(new FittingLayout.Cell(-i, 0), new FittingLayout.Cell(i, 0)));
                    }
                } else {
                    for (int row = -size; row <= size; row++) {
                        double a = slant(size, turn, 16 * row);
                        double b = slant(size, turn, 16 * row + 16);

                        for (int x = (int)Math.floor((Math.min(a, b) + 0.5) / 16.0); x <= Math.floor((Math.max(a, b) + 7.5) / 16.0); x++) {
                            if (x != 0) {
                                cells.add(new FittingLayout.Cell(x, row));
                            }
                        }
                    }
                }

                double north = -16 * size;
                double south = 16 + 16 * size;
                FittingLayout.Cell n = new FittingLayout.Cell(0, -size);
                FittingLayout.Cell s = new FittingLayout.Cell(0, size);
                List<FittingLayout.Contact> c = new ArrayList<>(
                    List.of(
                        new FittingLayout.Contact(n, 0, 4.0, north, "crossing.node0"),
                        new FittingLayout.Contact(s, 1, 4.0, south, "crossing.node1"),
                        new FittingLayout.Contact(n, 2, 12.0, north, "crossing.node2"),
                        new FittingLayout.Contact(s, 3, 12.0, south, "crossing.node3")
                    )
                );

                for (int i = 0; i < 2; i++) {
                    for (int end = 0; end < 2; end++) {
                        int id = 4 + 2 * i + end;
                        String name = "crossing.node" + id;
                        if (turn == 0) {
                            c.add(
                                new FittingLayout.Contact(
                                    new FittingLayout.Cell(end == 0 ? 1 - size : size - 1, 0), id, end == 0 ? 16 - 16 * size : 16 * size, 4 + 8 * i, name
                                )
                            );
                        } else {
                            int wire = turn > 0 ? i : 1 - i;
                            int over = end == 0 ? -size : size;
                            boolean ahead = end == 0 == turn < 0;
                            c.add(
                                new FittingLayout.Contact(
                                    new FittingLayout.Cell(over, ahead ? -size : size), id, 4 + 8 * wire + 16 * over, ahead ? north : south, name
                                )
                            );
                        }
                    }
                }

                return new FittingLayout(cells, c, new int[][]{{1, 0, -1, 0}, {3, 2, -1, 1}, {4, 5, -1, 2}, {6, 7, -1, 3}}, turn == 0 ? 2.0 : 4.0);
            }
        );
    }

    private static final FittingLayout TWO_WIRES = support(new FittingLayout.Contact(FIRST, 0, 4.0, 8.0, "support.left"), new FittingLayout.Contact(FIRST, 1, 12.0, 8.0, "support.right"));
    private static final FittingLayout ONE_WIRE = support(new FittingLayout.Contact(FIRST, 0, 8.0, 8.0, "support.middle"));

    private static FittingLayout support(FittingLayout.Contact... contacts) {
        return new FittingLayout(List.of(FIRST), List.of(contacts), List.of());
    }

    /** A support has no wires of its own, only contacts: as far apart as those of the other fittings, or a single one. */
    static FittingLayout ofSupport(boolean two) {
        return two ? TWO_WIRES : ONE_WIRE;
    }

    private static double slant(int size, int turn, double z) {
        return 4.0 + turn * (8.0 - z) * 32.0 * size / (32 * size + 16);
    }

    public static synchronized FittingLayout ofSwitch(int length, SwitchBlock.Kind kind) {
        return SWITCHES.computeIfAbsent(length, l -> new EnumMap<>(SwitchBlock.Kind.class))
            .computeIfAbsent(
                kind,
                k -> {
                    int end = 1 - length;
                    double z = 16 - 16 * length;
                    List<FittingLayout.Cell> cells = new ArrayList<>();

                    for (int i = 0; i < (k == SwitchBlock.Kind.BOTH ? (3 * length + 3) / 4 : length); i++) {
                        cells.add(new FittingLayout.Cell(0, -i));
                    }

                    int[] sides = k == SwitchBlock.Kind.LEFT ? new int[]{-1} : (k == SwitchBlock.Kind.RIGHT ? new int[]{1} : new int[]{-1, 1});

                    for (int side : sides) {
                        for (int i = length / 4; i < length; i++) {
                            cells.add(new FittingLayout.Cell(side, -i));
                        }
                    }

                    List<FittingLayout.Contact> c = new ArrayList<>(
                        List.of(
                            new FittingLayout.Contact(cells.get(0), 0, 4.0, 16.0, "switch.stem0"),
                            new FittingLayout.Contact(cells.get(0), 1, 12.0, 16.0, "switch.stem1")
                        )
                    );

                    for (int way = 0; way < 2; way++) {
                        String name = k.name(way);
                        int x = name.equals("left") ? -1 : (name.equals("right") ? 1 : 0);

                        for (int i = 0; i < 2; i++) {
                            c.add(new FittingLayout.Contact(new FittingLayout.Cell(x, end), i, x * 16 + 4 + 8 * i, z, "switch." + name + i));
                        }
                    }

                    return new FittingLayout(cells, c, new int[][]{{0, 2, 0, 0}, {1, 3, 0, 1}, {0, 4, 1, 0}, {1, 5, 1, 1}}, 2.0 + length / 2.0);
                }
            );
    }

    public record Cell(int x, int z) {
    }

    public record Contact(FittingLayout.Cell cell, int id, double x, double z, String name) {
        public Vec3 point() {
            return new Vec3(this.x / 16.0, 0.5, this.z / 16.0);
        }
    }

    /** A wire from one contact to another; bends: the points it is bent at between them, blocks. */
    public record Rail(int from, int to, int way, double dead0, double dead1, List<Vec3> bends) {
    }
}
