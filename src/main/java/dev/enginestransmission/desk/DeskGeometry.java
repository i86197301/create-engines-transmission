package dev.enginestransmission.desk;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class DeskGeometry {
    public static final double PANEL_Y = 9.0;
    public static final double PANEL_Z = 3.0;
    public static final double PANEL_LENGTH = 11.5;
    public static final double PANEL_DEGREES = -22.5;
    private static final double COS = Math.cos(Math.toRadians(22.5));
    private static final double SIN = Math.sin(Math.toRadians(22.5));
    static final double BACK_Z = 16.0;
    private static final double[][] BODY = new double[][]{
        {0.0, 0.0, 2.0, 16.0, 2.0, 16.0}, {0.0, 2.0, 3.0, 16.0, 9.0, 16.0}, {0.0, 9.0, 13.55, 16.0, 13.4, 16.0}
    };
    private static final double[] SLAB = new double[]{0.0, 3.0, 3.0, 16.0, 9.0, 14.5};
    public static final double[][] OUTLINE = new double[][]{
        BODY[0], BODY[1], BODY[2], {SLAB[0], SLAB[1], SLAB[2], SLAB[3], SLAB[4], SLAB[5], 0.0, -22.5, 8.0, 9.0, 3.0}
    };
    static final double[][] STEPS = new double[][]{
        {0.0, 0.0, 2.0, 16.0, 2.0, 16.0},
        {0.0, 2.0, 3.0, 16.0, 9.5, 16.0},
        {0.0, 9.5, 5.0, 16.0, 10.5, 16.0},
        {0.0, 10.5, 7.5, 16.0, 11.5, 16.0},
        {0.0, 11.5, 10.0, 16.0, 12.5, 16.0},
        {0.0, 12.5, 12.5, 16.0, 13.4, 16.0}
    };

    private DeskGeometry() {
    }

    public static Vec3 toWorld(DeskGeometry.Surface f, double u, double h, double v, Direction facing, BlockPos pos) {
        double[] d = f.to(u, h, v);
        double[] b = toBlock(d[0], d[1], d[2], facing);
        return new Vec3(pos.getX() + b[0] / 16.0, pos.getY() + b[1] / 16.0, pos.getZ() + b[2] / 16.0);
    }

    static int turns(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    static double[] toBlock(double x, double y, double z, Direction facing) {
        for (int i = turns(facing); i > 0; i--) {
            double nx = 16.0 - z;
            z = x;
            x = nx;
        }

        return new double[]{x, y, z};
    }

    static double[] toDesk(Vec3 at, BlockPos pos, Direction facing) {
        double x = (at.x - pos.getX()) * 16.0;
        double y = (at.y - pos.getY()) * 16.0;
        double z = (at.z - pos.getZ()) * 16.0;

        for (int i = turns(facing); i > 0; i--) {
            double nz = 16.0 - x;
            x = z;
            z = nz;
        }

        return new double[]{x, y, z};
    }

    @Nullable
    public static DeskGeometry.Aim aim(Direction facing, BlockPos pos, Vec3 hit, List<Placed> items) {
        double[] d = toDesk(hit, pos, facing);
        Placed best = null;
        double bestDist = 0.4;

        for (Placed p : items) {
            double[] s = p.kind.surface.from(d);
            boolean inWheel = p.kind == DeskBlock.Instrument.STEERING_WHEEL && Math.hypot(s[0] - p.u, s[2] - p.v) < 3.7 && s[1] > -0.015;
            double dist = inWheel ? 0.0 : (s[1] < 0.015 ? 9.0 : Math.max(0.0, p.footprint().distance(s[0], s[2])));
            if (dist < bestDist) {
                best = p;
                bestDist = dist;
            }
        }

        for (DeskGeometry.Surface f : DeskGeometry.Surface.values()) {
            double[] s = f.from(d);
            if (best != null ? best.kind.surface == f : Math.abs(s[1]) < 0.015 && f.bounds.distance(s[0], s[2]) < 0.05) {
                return new DeskGeometry.Aim(f, s[0], s[2], best);
            }
        }

        return null;
    }

    /** The same place on whole pixels of the desk, moved in by one where the instrument would stick out over the edge. */
    static DeskGeometry.Aim onPixels(DeskGeometry.Aim at, DeskBlock.Instrument kind, DeskGeometry.Rect bounds) {
        double u = Math.rint(at.u());
        double v = Math.rint(at.v());
        DeskGeometry.Rect r = kind.footprint(u, v);
        u += r.u1() < bounds.u1() - 0.001 ? 1.0 : (r.u2() > bounds.u2() + 0.001 ? -1.0 : 0.0);
        v += r.v1() < bounds.v1() - 0.001 ? 1.0 : (r.v2() > bounds.v2() + 0.001 ? -1.0 : 0.0);
        return new DeskGeometry.Aim(at.surface(), u, v, at.item());
    }

    static double onPlate(Direction facing, BlockPos pos, Placed p, double plate, Vec3 eye, Vec3 hit) {
        double[] e = p.kind.surface.from(toDesk(eye, pos, facing));
        double[] a = p.kind.surface.from(toDesk(hit, pos, facing));
        double down = e[1] - a[1];
        return down < 0.1 ? a[2] : a[2] + (a[2] - e[2]) * (a[1] - plate) / down;
    }

    static double[] turn(double[] p, int axis, double degrees, double ox, double oy, double oz) {
        double c = Math.cos(Math.toRadians(degrees));
        double s = Math.sin(Math.toRadians(degrees));
        double x = p[0] - ox;
        double y = p[1] - oy;
        double z = p[2] - oz;

        return switch (axis) {
            case 0 -> new double[]{x + ox, y * c - z * s + oy, y * s + z * c + oz};
            case 1 -> new double[]{x * c + z * s + ox, y + oy, -x * s + z * c + oz};
            default -> new double[]{x * c - y * s + ox, x * s + y * c + oy, z + oz};
        };
    }

    private static void instrument(DeskGeometry.Hit hit, double[] a, double[] b, Placed p, @Nullable DeskBlockEntity be) {
        double[] sa = p.kind.surface.from(a);
        double[] sb = p.kind.surface.from(b);
        sa[0] -= p.u;
        sb[0] -= p.u;
        sa[2] -= p.v;
        sb[2] -= p.v;

        for (double[] box : p.kind.fixed) {
            hit.box(sa, sb, box, false);
        }

        if (p.kind.moving.length != 0) {
            DeskGeometry.Motion m = be == null ? DeskGeometry.Motion.REST : be.motion(p, 1.0F);
            if (!m.hidden()) {
                double[] o = p.kind.pivot;

                for (double[] e : new double[][]{sa, sb}) {
                    double[] r = turn(new double[]{e[0] - o[0], e[1] - o[1] - m.lift(), e[2] - o[2]}, m.axis(), -m.degrees(), 0.0, 0.0, 0.0);
                    System.arraycopy(r, 0, e, 0, 3);
                }

                for (double[] box : p.kind.moving) {
                    hit.box(sa, sb, box, false);
                }
            }
        }
    }

    public record Aim(DeskGeometry.Surface surface, double u, double v, @Nullable Placed item) {
    }

    private static final class Hit {
        double t = 2.0;
        @Nullable
        Direction face;

        void box(double[] a, double[] b, double[] box, boolean keepFace) {
            if (box.length > 6) {
                a = DeskGeometry.turn(a, (int)box[6], -box[7], box[8], box[9], box[10]);
                b = DeskGeometry.turn(b, (int)box[6], -box[7], box[8], box[9], box[10]);
            }

            double in = -1.0;
            double out = 2.0;
            int axis = 0;

            for (int i = 0; i < 3; i++) {
                double d = b[i] - a[i];
                if (Math.abs(d) < 1.0E-12) {
                    if (a[i] < box[i] || a[i] > box[i + 3]) {
                        return;
                    }
                } else {
                    double t1 = ((d > 0.0 ? box[i] : box[i + 3]) - a[i]) / d;
                    double t2 = ((d > 0.0 ? box[i + 3] : box[i]) - a[i]) / d;
                    if (t1 > in) {
                        in = t1;
                        axis = i;
                    }

                    out = Math.min(out, t2);
                }
            }

            if (!(in < 0.0) && !(in > 1.0) && !(in > out) && !(in >= this.t)) {
                this.t = in;
                this.face = keepFace
                    ? Direction.fromAxisAndDirection(Axis.values()[axis], b[axis] > a[axis] ? AxisDirection.NEGATIVE : AxisDirection.POSITIVE)
                    : null;
            }
        }
    }

    public record Motion(int axis, float degrees, double lift, boolean hidden) {
        public static final DeskGeometry.Motion REST = new DeskGeometry.Motion(0, 0.0F, 0.0, false);

        static DeskGeometry.Motion turned(int axis, float degrees) {
            return new DeskGeometry.Motion(axis, degrees, 0.0, false);
        }
    }

    public record Rect(double u1, double v1, double u2, double v2) {
        public boolean overlaps(DeskGeometry.Rect o) {
            return this.u1 < o.u2 - 0.01 && o.u1 < this.u2 - 0.01 && this.v1 < o.v2 - 0.01 && o.v1 < this.v2 - 0.01;
        }

        public boolean inside(DeskGeometry.Rect o) {
            return this.u1 > o.u1 - 0.001 && this.v1 > o.v1 - 0.001 && this.u2 < o.u2 + 0.001 && this.v2 < o.v2 + 0.001;
        }

        DeskGeometry.Rect aside(double by) {
            return new DeskGeometry.Rect(this.u1 + by, this.v1, this.u2 + by, this.v2);
        }

        double distance(double u, double v) {
            return Math.max(Math.max(this.u1 - u, u - this.u2), Math.max(this.v1 - v, v - this.v2));
        }
    }

    static final class Shape extends VoxelShape {
        private final Direction facing;
        @Nullable
        private final DeskBlockEntity be;
        private final DoubleList[] coords;

        private Shape(Direction facing, @Nullable DeskBlockEntity be, DiscreteVoxelShape cells, DoubleList[] coords) {
            super(cells);
            this.facing = facing;
            this.be = be;
            this.coords = coords;
        }

        static DeskGeometry.Shape of(Direction facing, @Nullable DeskBlockEntity be) {
            double[][] boxes = new double[DeskGeometry.STEPS.length][];
            List<TreeSet<Double>> edges = List.of(new TreeSet<>(), new TreeSet<>(), new TreeSet<>());

            for (int i = 0; i < DeskGeometry.STEPS.length; i++) {
                double[] s = DeskGeometry.STEPS[i];
                double[] a = DeskGeometry.toBlock(s[0], s[1], s[2], facing);
                double[] b = DeskGeometry.toBlock(s[3], s[4], s[5], facing);
                boxes[i] = new double[6];

                for (int k = 0; k < 3; k++) {
                    boxes[i][k] = Math.min(a[k], b[k]) / 16.0;
                    boxes[i][k + 3] = Math.max(a[k], b[k]) / 16.0;
                    edges.get(k).add(boxes[i][k]);
                    edges.get(k).add(boxes[i][k + 3]);
                }
            }

            DoubleList[] c = new DoubleList[3];

            for (int k = 0; k < 3; k++) {
                c[k] = new DoubleArrayList(edges.get(k));
            }

            BitSetDiscreteVoxelShape cells = new BitSetDiscreteVoxelShape(c[0].size() - 1, c[1].size() - 1, c[2].size() - 1);

            for (int x = 0; x < c[0].size() - 1; x++) {
                for (int y = 0; y < c[1].size() - 1; y++) {
                    for (int z = 0; z < c[2].size() - 1; z++) {
                        double mx = (c[0].getDouble(x) + c[0].getDouble(x + 1)) / 2.0;
                        double my = (c[1].getDouble(y) + c[1].getDouble(y + 1)) / 2.0;
                        double mz = (c[2].getDouble(z) + c[2].getDouble(z + 1)) / 2.0;

                        for (double[] b : boxes) {
                            if (mx > b[0] && mx < b[3] && my > b[1] && my < b[4] && mz > b[2] && mz < b[5]) {
                                cells.fill(x, y, z);
                                break;
                            }
                        }
                    }
                }
            }

            return new DeskGeometry.Shape(facing, be, cells, c);
        }

        @Override
        public DoubleList getCoords(Axis axis) {
            return this.coords[axis.ordinal()];
        }

        @Nullable
        @Override
        public BlockHitResult clip(Vec3 from, Vec3 to, BlockPos pos) {
            double[] a = DeskGeometry.toDesk(from, pos, this.facing);
            double[] b = DeskGeometry.toDesk(to, pos, this.facing);
            DeskGeometry.Hit hit = new DeskGeometry.Hit();

            for (double[] box : DeskGeometry.BODY) {
                hit.box(a, b, box, true);
            }

            double[] sa = DeskGeometry.Surface.PANEL.from(a);
            double[] sb = DeskGeometry.Surface.PANEL.from(b);
            sa[1] += 9.0;
            sb[1] += 9.0;
            hit.box(sa, sb, DeskGeometry.SLAB, false);
            if (this.be != null) {
                for (Placed p : this.be.items()) {
                    DeskGeometry.instrument(hit, a, b, p, this.be);
                }

                for (int i = -1; i <= 1; i += 2) {
                    DeskBlockEntity d = this.be.beside(i);

                    for (Placed p : d == null ? List.<Placed>of() : d.items()) {
                        DeskGeometry.Rect r = p.footprint().aside(16.0 * i);
                        if (r.u2() > 0.0 && r.u1() < 16.0) {
                            double[] off = new double[]{a[0] - 16.0 * i, a[1], a[2]};
                            DeskGeometry.instrument(hit, off, new double[]{b[0] - 16.0 * i, b[1], b[2]}, p, d);
                        }
                    }
                }
            }

            if (hit.t > 1.0) {
                return null;
            }

            Direction face = hit.face == null ? Direction.UP : hit.face;
            if (face.getAxis().isHorizontal()) {
                face = Direction.from2DDataValue(face.get2DDataValue() + DeskGeometry.turns(this.facing) & 3);
            }

            return new BlockHitResult(from.lerp(to, hit.t), face, pos, false);
        }
    }

    public enum Surface {
        PANEL(new DeskGeometry.Rect(0.0, 3.0, 16.0, 14.5)),
        FRONT(new DeskGeometry.Rect(0.0, 2.0, 16.0, 9.0));

        public final DeskGeometry.Rect bounds;

        Surface(DeskGeometry.Rect bounds) {
            this.bounds = bounds;
        }

        double[] from(double[] p) {
            if (this == FRONT) {
                return new double[]{p[0], 3.0 - p[2], p[1]};
            }

            double y = p[1] - 9.0;
            double z = p[2] - 3.0;
            return new double[]{p[0], y * DeskGeometry.COS - z * DeskGeometry.SIN, y * DeskGeometry.SIN + z * DeskGeometry.COS + 3.0};
        }

        double[] to(double u, double h, double v) {
            if (this == FRONT) {
                return new double[]{u, v, 3.0 - h};
            }

            double z = v - 3.0;
            return new double[]{u, h * DeskGeometry.COS + z * DeskGeometry.SIN + 9.0, -h * DeskGeometry.SIN + z * DeskGeometry.COS + 3.0};
        }
    }
}
