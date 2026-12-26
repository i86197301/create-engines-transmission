package dev.enginestransmission.wire;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** What a click on a wire does with it: {@link TensionerClicks}. */
public class WireTensionerItem extends Item {
    public WireTensionerItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.tension.tensioner").withStyle(ChatFormatting.GRAY));
        for (String key : new String[]{"line", "take_tensioner"}) {
            tooltip.add(Component.translatable("create_engines_transmission.tension." + key).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
