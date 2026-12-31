package dev.enginestransmission.guide;

import dev.enginestransmission.client.GuideScreen;
import dev.enginestransmission.lock.HintItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The guide book. */
public class GuideItem extends HintItem {
    public GuideItem(Properties props) {
        super(props, "create_engines_transmission.guide.ui.hint");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            GuideScreen.open();
        }

        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
