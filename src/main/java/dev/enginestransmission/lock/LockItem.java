package dev.enginestransmission.lock;

import dev.enginestransmission.registry.ETComponents;
import dev.enginestransmission.registry.ETItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class LockItem extends BlockItem {
    public LockItem(Block block, Properties props) {
        super(block, props);
    }

    public static ItemStack stack(boolean keyOut) {
        ItemStack s = new ItemStack(ETItems.IGNITION_LOCK.get());
        if (keyOut) {
            s.set(ETComponents.KEY_OUT.get(), true);
        }

        return s;
    }

    public static boolean keyOut(ItemStack stack) {
        return stack.getOrDefault(ETComponents.KEY_OUT.get(), false);
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IgnitionLockBlockEntity be) {
            be.lock.install(keyOut(stack));
        }

        return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        if (keyOut(stack)) {
            tooltip.add(Component.translatable("create_engines_transmission.lock.item_no_key").withStyle(ChatFormatting.RED));
        }

        tooltip.add(Component.translatable("create_engines_transmission.instrument.lock.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.lock.item_where").withStyle(ChatFormatting.DARK_GRAY));
    }
}
