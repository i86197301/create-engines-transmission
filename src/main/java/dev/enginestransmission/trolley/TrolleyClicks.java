package dev.enginestransmission.trolley;

import com.simibubi.create.AllItems;
import dev.enginestransmission.client.TrolleyHands;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

@EventBusSubscriber(modid = "create_engines_transmission")
public final class TrolleyClicks {
    private TrolleyClicks() {
    }

    @SubscribeEvent
    public static void onConnector(RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            Level level = event.getLevel();
            if (level.getBlockState(event.getPos()).is(TrolleyRopeItem.ANCHORS)) {
                ItemStack stack = event.getItemStack();
                int node = TrolleyRopeItem.contactAt(level, event.getPos(), event.getHitVec().getLocation());
                TrolleyRopeItem.Start rope = TrolleyRopeItem.ropeAt(level, event.getPos(), node);
                TrolleyRopeItem.Start mine = TrolleyBaseBlockEntity.heldBy(event.getEntity());
                if (mine == null && (!stack.isEmpty() || rope == null)) {
                    if (rope == null || !AllItems.WRENCH.isIn(stack)) {
                        return;
                    }

                    TrolleyRopeItem.untie(level, event.getPos(), node, event.getEntity());
                } else if (level.isClientSide) {
                    TrolleyHands.connector(event.getPos(), node, rope, mine);
                }

                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }
}
