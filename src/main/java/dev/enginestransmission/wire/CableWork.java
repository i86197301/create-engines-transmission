package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.NodeConnectionPoint;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.AllSoundEvents;
import dev.enginestransmission.registry.ETComponents;
import io.netty.buffer.ByteBuf;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A carrying cable that is being put up; it stays in the hand till the end. First it is fixed where the line starts, then it is clamped on the
 * wire, and only once its other end is fixed too it is pulled tight and lifts the wire. The other end may be some spans further along the line.
 */
public record CableWork(InWorldNode start, Optional<NodeConnectionPoint> hold) {
    private static final Codec<NodeConnectionPoint> POINT = RecordCodecBuilder.create(
        i -> i.group(
                InWorldNode.CODEC.fieldOf("node1").forGetter(NodeConnectionPoint::node1),
                InWorldNode.CODEC.fieldOf("node2").forGetter(NodeConnectionPoint::node2),
                Codec.FLOAT.fieldOf("point").forGetter(NodeConnectionPoint::point)
            )
            .apply(i, NodeConnectionPoint::new)
    );
    public static final Codec<CableWork> CODEC = RecordCodecBuilder.create(
        i -> i.group(InWorldNode.CODEC.fieldOf("start").forGetter(CableWork::start), POINT.optionalFieldOf("hold").forGetter(CableWork::hold))
            .apply(i, CableWork::new)
    );
    public static final StreamCodec<ByteBuf, CableWork> STREAM_CODEC = StreamCodec.composite(
        InWorldNode.STREAM_CODEC, CableWork::start, ByteBufCodecs.optional(NodeConnectionPoint.STREAM_CODEC), CableWork::hold, CableWork::new
    );
    /** Spans that one cable goes over, at most. */
    private static final int LINE = 64;
    /** A click on a wire this near to its end is a click on what holds it, blocks. */
    private static final double END = 0.9;

    @Nullable
    public static CableWork of(ItemStack stack) {
        return stack.get(ETComponents.CABLE_WORK.get());
    }

    /** The contact that a click on a block means. */
    @Nullable
    public static InWorldNode contact(Level level, BlockPos pos, Vec3 hit) {
        return InWorldNode.closestNode(level, hit, 2.0F, pos);
    }

    /** The end of a wire that a click on it means; null = it is a click on the wire itself. */
    @Nullable
    public static InWorldNode end(Level level, NodeConnectionPoint p) {
        Vec3 a = p.node1().getPosition(level);
        Vec3 b = p.node2().getPosition(level);
        if (a == null || b == null) {
            return null;
        }

        double length = a.distanceTo(b);
        double near = Math.min(END, length / 4.0);
        if (p.point() * length < near) {
            return p.node1();
        } else {
            return (1.0F - p.point()) * length < near ? p.node2() : null;
        }
    }

    /** Why a cable cannot go on a wire; null = it can. */
    @Nullable
    public static String problem(WireData data) {
        if (Tension.has(data, true)) {
            return "already";
        } else {
            return WireRun.isTaut(data.length) ? "straight" : null;
        }
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("create_engines_transmission.tension." + key, args), true);
    }

    static boolean cancel(Player player, ItemStack stack) {
        if (stack.remove(ETComponents.CABLE_WORK.get()) == null) {
            return false;
        }

        say(player, "cable.cancelled");
        return true;
    }

    /** A click on what holds the wires: the first and the last step. */
    static void onHolder(ServerLevel level, Player player, ItemStack stack, InWorldNode node) {
        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
        CableWork work = of(stack);
        BlockPos pos = node.sourcePos();
        if (work == null) {
            InWorldNode from = wired(sd, node);
            if (from == null) {
                say(player, "cable.no_wire");
            } else {
                stack.set(ETComponents.CABLE_WORK.get(), new CableWork(from, Optional.empty()));
                AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos);
                say(player, "cable.start");
            }
        } else if (work.start.sourcePos().equals(pos)) {
            say(player, work.hold.isEmpty() ? "cable.start" : "cable.same");
        } else if (work.hold.isEmpty()) {
            say(player, "cable.wire_first");
        } else {
            work.finish(sd, level, player, stack, pos);
        }
    }

    /** A click on a wire: the step in the middle. */
    static void onWire(ServerLevel level, Player player, ItemStack stack, NodeConnectionPoint clicked) {
        CableWork work = of(stack);
        InWorldNode end = end(level, clicked);
        if (end != null && (work == null || work.hold.isPresent() && !work.start.sourcePos().equals(end.sourcePos()))) {
            onHolder(level, player, stack, end);
            return;
        }

        if (work == null) {
            say(player, "cable.point_first");
            return;
        }

        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
        InWorldNodeConnection wire = clicked.connection();
        WireData data = sd.getConnectionData(wire);
        if (data != null) {
            String problem = problem(data);
            Way way = problem == null ? way(sd, wire, work.start.sourcePos(), null) : null;
            if (way == null) {
                say(player, problem == null ? "cable.not_along" : problem);
            } else {
                NodeConnectionPoint at = wire.node1().equals(clicked.node1()) ? clicked : clicked.reverse();
                stack.set(ETComponents.CABLE_WORK.get(), new CableWork(way.start, Optional.of(at)));
                AllSoundEvents.WRENCH_ROTATE
                    .playOnServer(level, BlockPos.containing(Tension.at(level, at.node1()).lerp(Tension.at(level, at.node2()), at.point())));
                say(player, "cable.wire");
            }
        }
    }

    /** Both ends are fixed: every span between them gets its piece of the cable, and the wire goes up. */
    private void finish(InfrastructureSavedData sd, ServerLevel level, Player player, ItemStack stack, BlockPos to) {
        NodeConnectionPoint held = this.hold.orElseThrow();
        InWorldNodeConnection wire = held.connection();
        if (sd.getConnectionData(wire) == null) {
            stack.set(ETComponents.CABLE_WORK.get(), new CableWork(this.start, Optional.empty()));
            say(player, "cable.start");
            return;
        }

        Way way = way(sd, wire, this.start.sourcePos(), to);
        if (way == null) {
            say(player, "cable.not_there");
            return;
        }

        List<InWorldNodeConnection> bare = way.wires.stream().filter(w -> problem(sd.getConnectionData(w)) == null).toList();
        boolean free = player.getAbilities().instabuild;
        if (!free && stack.getCount() < bare.size()) {
            say(player, "cable.few", bare.size(), stack.getCount());
            return;
        }

        int done = 0;
        for (InWorldNodeConnection w : bare) {
            if (Tension.put(sd, level, w, sd.getConnectionData(w), Tension.CABLE.get(), w.equals(wire) ? held.point() : 0.5F)) {
                done++;
            }
        }

        if (done == 0) {
            say(player, bare.isEmpty() ? "already" : "no_place");
        } else {
            stack.remove(ETComponents.CABLE_WORK.get());
            if (!free) {
                stack.shrink(done);
            }

            AllSoundEvents.WRENCH_REMOVE.playOnServer(level, to);
            say(player, done > 1 ? "hung_many" : "hung", done);
        }
    }

    /** The contact itself if a wire is hooked to it, or else another one of the same block; null = nothing hangs there. */
    @Nullable
    private static InWorldNode wired(InfrastructureSavedData sd, InWorldNode node) {
        if (sd.getNodeData(node) != null && !sd.getConnections(node).isEmpty()) {
            return node;
        }

        for (InWorldNodeData n : sd.getNodesAt(node.sourcePos())) {
            if (!sd.getConnections(n).isEmpty()) {
                return n.node;
            }
        }

        return null;
    }

    /** The wires from one block to another with this one among them. If there is nowhere to go to yet, only those up to this wire. */
    @Nullable
    private static Way way(InfrastructureSavedData sd, InWorldNodeConnection wire, BlockPos from, @Nullable BlockPos to) {
        for (boolean back : new boolean[]{false, true}) {
            Way a = reach(sd, wire, back ? wire.node2() : wire.node1(), from);
            Way b = a == null || to == null ? null : reach(sd, wire, back ? wire.node1() : wire.node2(), to);
            if (a != null && (to == null || b != null)) {
                Set<InWorldNodeConnection> all = new LinkedHashSet<>(a.wires);
                all.add(wire);
                if (b != null) {
                    all.addAll(b.wires);
                }

                return new Way(a.start, List.copyOf(all));
            }
        }

        return null;
    }

    /** The shortest way from one end of a wire to a block, over other wires of the same kind. */
    @Nullable
    private static Way reach(InfrastructureSavedData sd, InWorldNodeConnection wire, InWorldNode end, BlockPos to) {
        Map<InWorldNode, InWorldNodeConnection> came = new HashMap<>();
        Deque<InWorldNode> next = new ArrayDeque<>(List.of(end));
        came.put(end, wire);
        while (!next.isEmpty()) {
            InWorldNode n = next.poll();
            if (n.sourcePos().equals(to)) {
                List<InWorldNodeConnection> wires = new ArrayList<>();
                for (InWorldNode i = n; !i.equals(end); i = other(came.get(i), i)) {
                    wires.add(came.get(i));
                }

                Collections.reverse(wires);
                return wires.size() < LINE ? new Way(n, wires) : null;
            }

            for (InWorldNodeConnection c : sd.getNodeData(n) == null ? List.<InWorldNodeConnection>of() : sd.getConnections(n)) {
                InWorldNode o = other(c, n);
                if (!c.equals(wire) && came.size() < 4096 && !came.containsKey(o) && sd.getConnectionData(c).wireType() == sd.getConnectionData(wire).wireType()) {
                    came.put(o, c);
                    next.add(o);
                }
            }
        }

        return null;
    }

    private static InWorldNode other(InWorldNodeConnection wire, InWorldNode n) {
        return wire.node1().equals(n) ? wire.node2() : wire.node1();
    }

    /** Wires one after another, and the contact at the far end of them. */
    private record Way(InWorldNode start, List<InWorldNodeConnection> wires) {
    }
}
