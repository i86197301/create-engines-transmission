package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.content.wire.interaction.WireInteractionBehaviour;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.NodeConnectionPoint;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import dev.enginestransmission.registry.ETItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** A click on a wire with a carrying cable in the hand; what it does depends on how far the work has got: {@link CableWork}. */
public class CableClicks extends WireInteractionBehaviour {
    @Override
    public boolean isActiveFor(ItemStack stack, Player player) {
        return stack.is(ETItems.CARRYING_CABLE.get());
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public int getWireDisplayColor(NodeConnectionPoint point, Level level, Player player, ItemStack stack) {
        CableWork work = CableWork.of(stack);
        InWorldNode end = CableWork.end(level, point);
        if (work == null) {
            return end == null ? TensionerClicks.TAKEN : TensionerClicks.FREE;
        }

        WireData data = WireRenderer.getConnectionData(point.connection());
        boolean last = end != null && work.hold().isPresent() && !work.start().sourcePos().equals(end.sourcePos());
        return last || data != null && CableWork.problem(data) == null ? TensionerClicks.FREE : TensionerClicks.TAKEN;
    }

    @Override
    public void interactWire(NodeConnectionPoint point, Level level, Player player, ItemStack stack) {
        if (level instanceof ServerLevel sl && player.mayBuild() && !(player.isShiftKeyDown() && CableWork.cancel(player, stack))) {
            CableWork.onWire(sl, player, stack, point);
        }
    }
}
