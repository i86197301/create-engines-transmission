package dev.enginestransmission.cable;

import com.george_vi.electroenergetics.content.wire_spool.WireSpoolItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;

public class PowerWireSpoolItem extends WireSpoolItem {
    public PowerWireSpoolItem(Properties properties) {
        super(properties, PowerWire.TYPE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.power_wire.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
