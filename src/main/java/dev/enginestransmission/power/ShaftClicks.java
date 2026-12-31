package dev.enginestransmission.power;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import dev.enginestransmission.registry.ETBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

/** A magnet on a shaft of Create makes it a piece of a rotor, wires from one shaft to another make a coil of a stator. */
@EventBusSubscriber(modid = "create_engines_transmission")
public final class ShaftClicks {
    private ShaftClicks() {
    }

    @SubscribeEvent
    public static void onShaft(RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        // A spool that carries something has an electric wire begun with it: that one is not for the stator.
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || !player.mayBuild() || !stack.getComponentsPatch().isEmpty()) {
            return;
        }

        BlockState shaft = event.getLevel().getBlockState(event.getPos());
        if (Winder.isWire(stack) && (AllBlocks.SHAFT.has(shaft) || shaft.getBlock() instanceof PowerShaftBlock
            || shaft.getBlock() instanceof TiltedShaftBlock || shaft.getBlock() instanceof StatorCoilBlock)) {
            ItemInteractionResult wound = Winder.click(stack, event.getLevel(), event.getPos(), player);
            event.setCanceled(true);
            event.setCancellationResult(wound.result());
        } else if (AllBlocks.SHAFT.has(shaft)) {
            BlockState section = ETBlocks.POWER_SHAFT.get().defaultBlockState().setValue(PowerShaftBlock.AXIS, shaft.getValue(ShaftBlock.AXIS));
            ItemInteractionResult done = PowerShaftBlock.put(stack, section, event.getLevel(), event.getPos(), player);
            if (done.consumesAction()) {
                event.setCanceled(true);
                event.setCancellationResult(done.result());
            }
        }
    }
}
