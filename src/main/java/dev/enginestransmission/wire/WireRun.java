package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.CEEDataComponents;
import com.george_vi.electroenergetics.CEEItems;
import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.config.CEEConfigs;
import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.WireType.Dyeable;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.simibubi.create.AllSoundEvents;
import dev.enginestransmission.cable.ThrottleCableSpoolItem;
import dev.enginestransmission.registry.ETBlocks;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WireRun {
    private static final int LANES = 3;
    private static final int LOOK = 5000;
    private static final int SLIDE = 12;
    private static final long TAUT = 5904357L;
    private static final long TAUT_BITS = 16777215L;

    private WireRun() {
    }

    public static double taut(double length) {
        return Double.longBitsToDouble(Double.doubleToLongBits(length) & -16777216L | 5904357L);
    }

    public static boolean isTaut(double length) {
        return (Double.doubleToLongBits(length) & 16777215L) == 5904357L;
    }

    @Nullable
    public static WireType type(ItemStack stack) {
        if (stack.getItem() instanceof WireSpoolItem && !(stack.getItem() instanceof ThrottleCableSpoolItem)) {
            for (WireType t : CEERegistries.WIRE_TYPE) {
                if (!t.isDecorative() && t.getSpooledItem() == stack.getItem()) {
                    return t;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    public static WireRun.Plan plan(Level level, ItemStack stack, WireType type, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState s = level.getBlockState(pos);
        double off = 0.02 + type.getThickness() / 2.0F;
        InWorldNode from = stack.get(CEEDataComponents.SELECTED_NODE);
        InWorldNode to = null;
        Vec3 start = from == null ? null : at(level, from);
        if (start == null) {
            from = null;
        }

        if (s.getBlock() instanceof ElectricalDeviceBlock) {
            to = InWorldNode.closestNode(level, hit.getLocation(), s.getBlock() instanceof WireClipBlock ? 0.6F : 0.3F, pos);
        }

        WireRun.Spot end = null;
        if (to == null) {
            end = spot(level, hit, off);
            if (end == null) {
                return new WireRun.Plan(from, start, List.of(), null, null, hit.getLocation(), "no_surface");
            }

            if (level.getBlockEntity(end.cell) instanceof WireClipBlockEntity be && be.near(end.at, 0.12) >= 0) {
                to = new InWorldNode(be.near(end.at, 0.12), end.cell);
            }
        }

        Vec3 finish = to != null ? at(level, to) : end.at;
        if (finish == null) {
            return new WireRun.Plan(from, start, List.of(), null, null, hit.getLocation(), "no_surface");
        }

        if (from == null) {
            return new WireRun.Plan(null, null, List.of(), to, end, finish, null);
        }

        if (from.equals(to)) {
            return new WireRun.Plan(from, start, List.of(), to, end, finish, "same");
        }

        List<WireRun.Spot> via = List.of();
        WireRun.Spot a = clip(level, from);
        WireRun.Spot b = to == null ? end : clip(level, to);
        if (a != null && b != null && SableCompanion.INSTANCE.getContaining(level, from.sourcePos()) == SableCompanion.INSTANCE.getContaining(level, pos)) {
            List<WireRun.Spot> found = new WireRun.Router(level, off).route(a, b);
            if (found != null) {
                via = found;
            }
        }

        WireRun.Plan plan = new WireRun.Plan(from, start, via, to, end, finish, null);
        List<Vec3> points = plan.points();
        String problem = null;

        for (int i = 1; i < points.size(); i++) {
            if (far(level, points.get(i - 1), points.get(i)) > type.getMaxLength()) {
                problem = "too_long";
            }
        }

        return problem == null ? plan : new WireRun.Plan(from, start, via, to, end, finish, problem);
    }

    private static double far(Level level, Vec3 a, Vec3 b) {
        return Math.sqrt(SableCompanion.INSTANCE.distanceSquaredWithSubLevels(level, a, b));
    }

    @Nullable
    private static Vec3 at(Level level, InWorldNode n) {
        Vec3 p = n.getLocalPosition(level);
        return p == null ? null : p.add(n.sourcePos().getX(), n.sourcePos().getY(), n.sourcePos().getZ());
    }

    @Nullable
    private static WireRun.Spot clip(Level level, InWorldNode n) {
        return level.getBlockEntity(n.sourcePos()) instanceof WireClipBlockEntity be ? be.spot(n.id()) : null;
    }

    @Nullable
    private static WireRun.Spot spot(Level level, BlockHitResult hit, double off) {
        BlockState s = level.getBlockState(hit.getBlockPos());
        if (!(s.getBlock() instanceof WireClipBlock) && !s.getShape(level, hit.getBlockPos()).isEmpty()) {
            Direction f = hit.getDirection();
            Vec3 p = hit.getLocation();

            for (Axis axis : Axis.values()) {
                double v = p.get(axis);
                p = p.with(axis, axis == f.getAxis() ? v + off * f.getAxisDirection().getStep() : lane(v));
            }

            BlockPos cell = BlockPos.containing(p);
            if (!room(level, cell)) {
                cell = cell.relative(f);
            }

            return room(level, cell) ? new WireRun.Spot(p, f, null, cell) : null;
        } else {
            return null;
        }
    }

    private static double lane(double v) {
        return (Math.floor(v * 3.0) + 0.5) / 3.0;
    }

    static boolean room(Level level, BlockPos p) {
        if (level.isLoaded(p) && !level.isOutsideBuildHeight(p)) {
            BlockState s = level.getBlockState(p);
            return s.getBlock() instanceof WireClipBlock || s.canBeReplaced() && s.getFluidState().isEmpty();
        } else {
            return false;
        }
    }

    public static void use(ServerLevel level, Player player, ItemStack stack, WireType type, BlockHitResult hit) {
        WireRun.Plan plan = plan(level, stack, type, hit);
        if (plan.problem != null) {
            if (!plan.problem.equals("same")) {
                say(player, plan.problem);
                AllSoundEvents.DENY.playOnServer(level, hit.getBlockPos());
            }
        } else {
            boolean free = player.isCreative();
            int spools = plan.spools(type);
            if (!free && stack.getCount() < spools) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.wire.spools", spools), true);
                AllSoundEvents.DENY.playOnServer(level, hit.getBlockPos());
            } else {
                InfrastructureSavedData sd = InfrastructureSavedData.load(level);
                if (type instanceof Dyeable d && player.getOffhandItem().getItem() instanceof DyeItem di) {
                    type = d.getDyed(di.getDyeColor());
                }

                List<InWorldNode> ends = new ArrayList<>();

                for (WireRun.Spot s : plan.via) {
                    ends.add(put(level, s));
                }

                ends.add(plan.to != null ? plan.to : put(level, plan.end));
                InWorldNode last = plan.from;
                int laid = 0;

                for (InWorldNode n : ends) {
                    if (last != null && n != null && ready(level, sd, last) && ready(level, sd, n) && !sd.isConnected(last, n)) {
                        Vec3 a = sd.getNodePosition(last);
                        Vec3 b = sd.getNodePosition(n);
                        if (a != null && b != null && a.distanceTo(b) > 0.01) {
                            sd.connect(last, n, new WireData(type, 0.0F, Collections.emptyList(), taut(a.distanceTo(b))));
                            laid++;
                        }
                    }

                    if (n != null) {
                        last = n;
                    }
                }

                if (!free && laid > 0) {
                    stack.shrink(spools);
                    if (!CEEConfigs.server().alternateWirePlacement.get()) {
                        player.getInventory().placeItemBackInInventory(CEEItems.EMPTY_SPOOL.asStack(spools));
                    }
                }

                if (last == null || stack.isEmpty() || plan.from != null && !(level.getBlockState(last.sourcePos()).getBlock() instanceof WireClipBlock)) {
                    stack.remove(CEEDataComponents.SELECTED_NODE);
                } else {
                    stack.set(CEEDataComponents.SELECTED_NODE, last);
                }

                level.playSound((Player)null, BlockPos.containing(plan.finish), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
                if (plan.from == null) {
                    say(player, "started");
                }
            }
        }
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable("create_engines_transmission.wire." + key), true);
    }

    private static boolean ready(ServerLevel level, InfrastructureSavedData sd, InWorldNode n) {
        BlockState s = level.getBlockState(n.sourcePos());
        if (s.getBlock() instanceof ElectricalDeviceBlock<?> db) {
            db.ensureNodesExist(level, n.sourcePos(), s);
        }

        return sd.getNodeData(n) != null;
    }

    @Nullable
    private static InWorldNode put(ServerLevel level, WireRun.Spot s) {
        if (!(level.getBlockState(s.cell).getBlock() instanceof WireClipBlock)) {
            if (!room(level, s.cell)) {
                return null;
            }

            level.setBlock(s.cell, ETBlocks.WIRE_CLIP.get().defaultBlockState(), 3);
        }

        return level.getBlockEntity(s.cell) instanceof WireClipBlockEntity be ? new InWorldNode(be.add(s), s.cell) : null;
    }

    private static final class Edge {
        WireRun.Step a;
        WireRun.Step b;
        Axis along;
        double lo;
        double hi;
        Vec3 at;
    }

    public record Plan(
        @Nullable InWorldNode from,
        @Nullable Vec3 start,
        List<WireRun.Spot> via,
        @Nullable InWorldNode to,
        @Nullable WireRun.Spot end,
        Vec3 finish,
        @Nullable String problem
    ) {
        public int wires() {
            return this.from == null ? 0 : this.via.size() + 1;
        }

        public int spools(WireType type) {
            double far = 0.0;
            List<Vec3> all = this.points();

            for (int i = 1; i < all.size(); i++) {
                far += all.get(i - 1).distanceTo(all.get(i));
            }

            return this.wires() == 0 ? 0 : Math.max((this.wires() + 3) / 4, (int)Math.ceil(far / type.getMaxLength()));
        }

        public List<Vec3> points() {
            List<Vec3> out = new ArrayList<>();
            if (this.start != null) {
                out.add(this.start);
            }

            for (WireRun.Spot s : this.via) {
                out.add(s.at);
            }

            out.add(this.finish);
            return out;
        }
    }

    private static final class Router {
        final Level level;
        final double off;
        final Map<BlockPos, Boolean> free = new HashMap<>();
        final Map<WireRun.Step, Boolean> sturdy = new HashMap<>();

        Router(Level level, double off) {
            this.level = level;
            this.off = off;
        }

        boolean free(BlockPos p) {
            return this.free.computeIfAbsent(p, q -> {
                if (!this.level.isLoaded(q)) {
                    return false;
                }

                BlockState s = this.level.getBlockState(q);
                return s.isAir() || s.getBlock() instanceof WireClipBlock || s.getCollisionShape(this.level, q).isEmpty();
            });
        }

        boolean surface(WireRun.Step s) {
            return this.free(s.cell) && this.sturdy.computeIfAbsent(s, k -> {
                BlockPos q = k.cell.relative(k.face.getOpposite());
                return this.level.isLoaded(q) && this.level.getBlockState(q).isFaceSturdy(this.level, q, k.face);
            });
        }

        double height(WireRun.Step s) {
            int step = s.face.getAxisDirection().getStep();
            return s.cell.get(s.face.getAxis()) + (step > 0 ? 0 : 1) + step * this.off;
        }

        Set<WireRun.Step> steps(WireRun.Spot s) {
            Set<WireRun.Step> out = new LinkedHashSet<>();

            for (Direction f : new Direction[]{s.face, s.other}) {
                if (f != null) {
                    Direction g = f == s.face ? s.other : s.face;

                    for (Vec3 p : g == null ? List.of(s.at) : List.of(s.at, s.at.relative(g, -0.25))) {
                        WireRun.Step k = new WireRun.Step(BlockPos.containing(p), f);
                        if (this.surface(k) && Math.abs(this.height(k) - s.at.get(f.getAxis())) < 0.1) {
                            out.add(k);
                        }
                    }
                }
            }

            return out;
        }

        @Nullable
        List<WireRun.Spot> route(WireRun.Spot from, WireRun.Spot to) {
            List<WireRun.Step> path = this.path(this.steps(from), this.steps(to), BlockPos.containing(to.at));
            if (path == null) {
                return null;
            }

            List<WireRun.Edge> edges = new ArrayList<>();
            List<List<WireRun.Step>> flats = new ArrayList<>(List.of(new ArrayList<>()));

            for (int i = 0; i < path.size(); i++) {
                flats.getLast().add(path.get(i));
                if (i + 1 != path.size() && path.get(i).face != path.get(i + 1).face) {
                    edges.add(this.edge(path.get(i), path.get(i + 1)));
                    flats.add(new ArrayList<>());
                }
            }

            for (int n = 0; n < 24; n++) {
                for (int i = 0; i < edges.size(); i++) {
                    WireRun.Edge e = edges.get(i);
                    Vec3 a = i == 0 ? from.at : edges.get(i - 1).at;
                    Vec3 b = i + 1 == edges.size() ? to.at : edges.get(i + 1).at;
                    double da = across(a, e);
                    double db = across(b, e);
                    double t = da + db < 1.0E-6 ? e.at.get(e.along) : (a.get(e.along) * db + b.get(e.along) * da) / (da + db);
                    e.at = e.at.with(e.along, Math.clamp(t, e.lo + 0.05, e.hi - 0.05));
                }
            }

            List<WireRun.Spot> out = new ArrayList<>();
            Vec3 last = from.at;

            for (int i = 0; i < flats.size(); i++) {
                WireRun.Spot next = i < edges.size() ? this.onLane(edges.get(i)) : to;
                if (next == null || !this.flat(flats.get(i), last, next.at, out)) {
                    return null;
                }

                if (i < edges.size()) {
                    out.add(next);
                }

                last = next.at;
            }

            return out;
        }

        private static double across(Vec3 p, WireRun.Edge e) {
            Vec3 d = p.subtract(e.at).with(e.along, 0.0);
            return d.length();
        }

        WireRun.Edge edge(WireRun.Step a, WireRun.Step b) {
            WireRun.Edge e = new WireRun.Edge();
            e.a = a;
            e.b = b;

            for (Axis x : Axis.values()) {
                if (x != a.face.getAxis() && x != b.face.getAxis()) {
                    e.along = x;
                }
            }

            int c = a.cell.get(e.along);
            e.lo = c;
            e.hi = c + 1;

            for (int side = -1; side <= 1; side += 2) {
                for (int i = 1; i <= 12; i++) {
                    BlockPos p = a.cell.relative(e.along, side * i);
                    BlockPos q = b.cell.relative(e.along, side * i);
                    if (!this.surface(new WireRun.Step(p, a.face))
                        || !this.surface(new WireRun.Step(q, b.face))
                        || !this.free(p.relative(b.face)) && !p.equals(q)) {
                        break;
                    }

                    if (side < 0) {
                        e.lo = c - i;
                    } else {
                        e.hi = c + i + 1;
                    }
                }
            }

            e.at = Vec3.ZERO.with(e.along, c + 0.5).with(a.face.getAxis(), this.height(a)).with(b.face.getAxis(), this.height(b));
            return e;
        }

        @Nullable
        WireRun.Spot onLane(WireRun.Edge e) {
            for (int i = 0; i < 12; i++) {
                double t = WireRun.lane(e.at.get(e.along)) + (i % 2 == 0 ? -i / 2 : (i + 1) / 2) / 3.0;
                if (!(t < e.lo) && !(t > e.hi)) {
                    Vec3 p = e.at.with(e.along, t);
                    int shift = (int)Math.floor(t) - e.a.cell.get(e.along);
                    BlockPos a = e.a.cell.relative(e.along, shift);
                    BlockPos b = e.b.cell.relative(e.along, shift);

                    for (BlockPos cell : a.equals(b) ? List.of(a) : List.of(a.relative(e.b.face), a, b)) {
                        if (WireRun.room(this.level, cell) && !this.taken(cell, p)) {
                            return new WireRun.Spot(p, e.a.face, e.b.face, cell);
                        }
                    }
                }
            }

            return null;
        }

        boolean taken(BlockPos cell, Vec3 p) {
            return this.level.getBlockEntity(cell) instanceof WireClipBlockEntity be && be.near(p, 0.2) >= 0;
        }

        boolean flat(List<WireRun.Step> cells, Vec3 from, Vec3 to, List<WireRun.Spot> out) {
            int next = 0;

            while (!this.clear(from, to, cells.getFirst().face)) {
                WireRun.Spot best = null;

                for (int i = cells.size() - 1; i >= next && best == null; i--) {
                    WireRun.Step c = cells.get(i);

                    for (int lane = 0; lane < 9 && best == null; lane++) {
                        int n = (lane + 4) % 9;
                        Vec3 p = Vec3.ZERO.with(c.face.getAxis(), this.height(c));

                        for (Axis x : Axis.values()) {
                            if (x != c.face.getAxis()) {
                                p = p.with(x, c.cell.get(x) + (n % 3 + 0.5) / 3.0);
                                n /= 3;
                            }
                        }

                        if (p.distanceTo(from) > 0.3 && WireRun.room(this.level, c.cell) && !this.taken(c.cell, p) && this.clear(from, p, c.face)) {
                            best = new WireRun.Spot(p, c.face, null, c.cell);
                            next = i + 1;
                        }
                    }
                }

                if (best == null) {
                    return false;
                }

                out.add(best);
                from = best.at;
            }

            return true;
        }

        boolean clear(Vec3 a, Vec3 b, Direction face) {
            double d = a.distanceTo(b);
            int n = Math.max(1, (int)Math.ceil(d / 0.2));

            for (int i = 0; i <= n; i++) {
                double at = d * i / n;
                if (!(at < 0.2) && !(at > d - 0.2) && !this.surface(new WireRun.Step(BlockPos.containing(a.lerp(b, at / d)), face))) {
                    return false;
                }
            }

            return true;
        }

        @Nullable
        List<WireRun.Step> path(Set<WireRun.Step> from, Set<WireRun.Step> to, BlockPos goal) {
            if (!from.isEmpty() && !to.isEmpty()) {
                Map<WireRun.Step, WireRun.Step> came = new HashMap<>();
                Map<WireRun.Step, Double> cost = new HashMap<>();

                record Open(WireRun.Step step, double cost, double guess) {
                }

                PriorityQueue<Open> open = new PriorityQueue<>(Comparator.comparingDouble(Open::guess));

                for (WireRun.Step s : from) {
                    cost.put(s, 0.0);
                    open.add(new Open(s, 0.0, 0.0));
                }

                for (int looked = 0; !open.isEmpty() && looked < 5000; looked++) {
                    Open o = open.poll();
                    if (!(o.cost > cost.get(o.step))) {
                        if (to.contains(o.step)) {
                            LinkedList<WireRun.Step> out = new LinkedList<>();

                            for (WireRun.Step s = o.step; s != null; s = came.get(s)) {
                                out.addFirst(s);
                            }

                            return new ArrayList<>(out);
                        }

                        BlockPos c = o.step.cell;
                        Direction f = o.step.face;

                        for (Direction d : Direction.values()) {
                            if (d.getAxis() != f.getAxis()) {
                                BlockPos side = c.relative(d);
                                BlockPos round = side.relative(f.getOpposite());
                                WireRun.Step[] ways = new WireRun.Step[]{
                                    new WireRun.Step(c, d.getOpposite()), new WireRun.Step(side, f), this.free(side) ? new WireRun.Step(round, d) : null
                                };
                                double[] costs = new double[]{0.6, 1.0, 1.2};

                                for (int i = 0; i < 3; i++) {
                                    if (ways[i] != null && this.surface(ways[i])) {
                                        double k = o.cost + costs[i];
                                        if (!(k >= cost.getOrDefault(ways[i], Double.MAX_VALUE))) {
                                            cost.put(ways[i], k);
                                            came.put(ways[i], o.step);
                                            open.add(new Open(ways[i], k, k + 0.6 * ways[i].cell.distManhattan(goal)));
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                return null;
            } else {
                return null;
            }
        }
    }

    public record Spot(Vec3 at, Direction face, @Nullable Direction other, BlockPos cell) {
    }

    private record Step(BlockPos cell, Direction face) {
    }
}
