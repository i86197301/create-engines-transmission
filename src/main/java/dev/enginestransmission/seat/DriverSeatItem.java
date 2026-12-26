package dev.enginestransmission.seat;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.block.Block;

public class DriverSeatItem extends BlockItem {
    public DriverSeatItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.driver_seat.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.driver_seat.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
