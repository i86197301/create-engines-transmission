package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.content.wire.interaction.WireInteractionBehaviour;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.NodeConnectionPoint;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.simibubi.create.AllSoundEvents;
import dev.enginestransmission.desk.PixelSnap;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/** A click on a wire with a tensioner in the hand. With Ctrl held the whole line gets them, as many on each span as it needs. */
public class TensionerClicks extends WireInteractionBehaviour {
    /** Spans done at one click with Ctrl, at most. */
    private static final int LINE = 64;
    static final int FREE = 10411635;
    static final int TAKEN = 16740721;

    @Override
    public boolean isActiveFor(ItemStack stack, Player player) {
        return stack.is(ETItems.WIRE_TENSIONER.get());
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public int getWireDisplayColor(NodeConnectionPoint point, Level level, Player player, ItemStack stack) {
        WireData data = point == null ? null : WireRenderer.getConnectionData(point.connection());
        return data == null || problem(data) == null ? FREE : TAKEN;
    }

    @Nullable
    private static String problem(WireData data) {
        if (Tension.has(data, true)) {
            return "already";
        } else if (Tension.count(data) >= Tension.need(data)) {
            return "has";
        } else {
            return data.wireType().getSag() == 0.0F ? "straight" : null;
        }
    }

    @Override
    public void interactWire(NodeConnectionPoint point, Level level, Player player, ItemStack stack) {
        if (level instanceof ServerLevel sl && player.mayBuild()) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);
            InWorldNodeConnection clicked = point.connection();
            WireData data = sd.getConnectionData(clicked);
            if (data != null) {
                String said = problem(data);
                boolean all = PixelSnap.on(player);
                int done = 0;
                int spans = 0;
                int more = 0;
                for (InWorldNodeConnection wire : all ? line(sd, clicked) : List.of(clicked)) {
                    int before = done;
                    WireData d = sd.getConnectionData(wire);
                    while (d != null && problem(d) == null && !stack.isEmpty() && (all || done == 0)) {
                        if (!Tension.put(sd, sl, wire, d, Tension.TENSIONER.get(), all ? Tension.next(d) : point.point())) {
                            said = said == null ? "no_place" : said;
                            break;
                        }

                        done++;
                        if (!player.getAbilities().instabuild) {
                            stack.shrink(1);
                        }

                        d = sd.getConnectionData(wire);
                    }

                    spans += done > before ? 1 : 0;
                    more += d != null && problem(d) == null ? Tension.need(d) - Tension.count(d) : 0;
                }

                if (done > 0) {
                    WireData now = sd.getConnectionData(clicked);
                    String key = "create_engines_transmission.tension.";
                    player.displayClientMessage(
                        !all && now != null
                            ? Component.translatable(key + "done", Tension.count(now), Tension.need(now))
                            : (more > 0 ? Component.translatable(key + "done_more", spans, more) : Component.translatable(key + "done_many", spans)),
                        true
                    );
                    AllSoundEvents.WRENCH_ROTATE
                        .playOnServer(level, BlockPos.containing(Tension.at(sl, point.node1()).lerp(Tension.at(sl, point.node2()), point.point())));
                } else {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.tension." + said), true);
                }
            }
        }
    }

    /** The spans of a line that has this one, nearest first: it goes on where a wire of the same kind is hooked to just one other. */
    private static Collection<InWorldNodeConnection> line(InfrastructureSavedData sd, InWorldNodeConnection from) {
        Set<InWorldNodeConnection> out = new LinkedHashSet<>(List.of(from));
        Deque<InWorldNodeConnection> next = new ArrayDeque<>(out);
        while (!next.isEmpty() && out.size() < LINE) {
            InWorldNodeConnection wire = next.poll();
            for (InWorldNode n : new InWorldNode[]{wire.node1(), wire.node2()}) {
                Collection<InWorldNodeConnection> here = sd.getNodeData(n) == null ? List.of() : sd.getConnections(n);
                if (here.size() == 2) {
                    for (InWorldNodeConnection c : here) {
                        if (out.size() < LINE && sd.getConnectionData(c).wireType() == sd.getConnectionData(from).wireType() && out.add(c)) {
                            next.add(c);
                        }
                    }
                }
            }
        }

        return out;
    }
}
