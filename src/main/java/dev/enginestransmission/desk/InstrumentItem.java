package dev.enginestransmission.desk;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;

public class InstrumentItem extends Item {
    public final DeskBlock.Instrument instrument;

    public InstrumentItem(DeskBlock.Instrument instrument, Properties props) {
        super(props);
        this.instrument = instrument;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        String id = this.instrument.name().toLowerCase();
        tooltip.add(Component.translatable("create_engines_transmission.instrument." + id + ".tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(
            Component.translatable("create_engines_transmission.instrument.put_on" + (this.instrument.surface == DeskGeometry.Surface.FRONT ? "_front" : ""))
                .withStyle(ChatFormatting.DARK_GRAY)
        );
    }
}
