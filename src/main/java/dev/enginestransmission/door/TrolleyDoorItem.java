package dev.enginestransmission.door;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.block.Block;

public class TrolleyDoorItem extends DoubleHighBlockItem {
    public TrolleyDoorItem(Block block, Properties props) {
        super(block, props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.create_engines_transmission.trolley_door.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("block.create_engines_transmission.trolley_door.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
