package dev.enginestransmission.cable;

import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class ThrottleCableSpoolItem extends WireSpoolItem {
    public ThrottleCableSpoolItem(Properties properties) {
        super(properties, ThrottleCable.TYPE);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ThrottleCable.PLACING.set(true);

        try {
            return super.useOn(context);
        } finally {
            ThrottleCable.PLACING.set(false);
        }
    }

    @Override
    public void interactDetachedNode(InWorldNode hoveredNode, Player player, Level level, ItemStack heldItem) {
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.throttle_cable.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
