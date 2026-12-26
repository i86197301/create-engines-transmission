package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.simulation.WireType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

@EventBusSubscriber(modid = "create_engines_transmission")
public final class WireClipClicks {
    private WireClipClicks() {
    }

    @SubscribeEvent
    public static void onClick(RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity().isShiftKeyDown() && event.getEntity().mayBuild()) {
            WireType type = WireRun.type(event.getItemStack());
            if (type != null) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                if (event.getLevel() instanceof ServerLevel level) {
                    WireRun.use(level, event.getEntity(), event.getItemStack(), type, event.getHitVec());
                }
            }
        }
    }
}
