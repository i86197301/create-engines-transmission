package dev.enginestransmission.meter;

import com.george_vi.electroenergetics.content.energy_meter.EnergyMeterItem;
import java.util.List;
import java.util.StringJoiner;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;

public class MultiPoleMeterItem extends EnergyMeterItem {
    private final int poles;

    public MultiPoleMeterItem(MultiPoleMeterBlock block, Properties props) {
        super(block, props);
        this.poles = block.poles;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tooltip, flag);
        StringJoiner j = new StringJoiner(" ");

        for (int k = 0; k < this.poles; k++) {
            j.add(MultiPoleMeterBlock.poleName(this.poles, k));
        }

        tooltip.add(Component.translatable("create_engines_transmission.meter.tooltip", j.toString()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.meter.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
