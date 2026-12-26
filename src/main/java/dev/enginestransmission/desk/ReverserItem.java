package dev.enginestransmission.desk;

import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.registry.ETComponents;
import dev.enginestransmission.registry.ETItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;

public class ReverserItem extends InstrumentItem {
    public ReverserItem(Properties props) {
        super(DeskBlock.Instrument.REVERSER, props);
    }

    static ItemStack stack(boolean keyOut) {
        ItemStack s = new ItemStack(ETItems.INSTRUMENTS.get(DeskBlock.Instrument.REVERSER).get());
        if (keyOut) {
            s.set(ETComponents.KEY_OUT.get(), true);
        }

        return s;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        if (LockItem.keyOut(stack)) {
            tooltip.add(Component.translatable("create_engines_transmission.lock.item_no_key").withStyle(ChatFormatting.RED));
        }

        super.appendHoverText(stack, ctx, tooltip, flag);
    }
}
