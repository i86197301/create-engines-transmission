package dev.enginestransmission.trolley;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class GraphiteInsertItem extends Item {
    public GraphiteInsertItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.getBlockEntity(ctx.getClickedPos()) instanceof TrolleyBaseBlockEntity be) {
            if (!level.isClientSide) {
                put(be, TrolleyBaseBlock.poleAt(be.getBlockState(), be.getBlockPos(), ctx.getClickLocation()), ctx.getPlayer(), ctx.getItemInHand());
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    public static void put(TrolleyBaseBlockEntity be, int pole, Player player, ItemStack stack) {
        String problem = be.renewInsert(pole);
        if (problem == null) {
            be.getLevel().playSound((Player)null, be.getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
            if (player == null || !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        if (player != null) {
            player.displayClientMessage(
                Component.translatable("create_engines_transmission.trolley.insert." + (problem == null ? "done" : problem), be.poleName(pole)), true
            );
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) {
            tooltip.add(Component.translatable("create_engines_transmission.trolley.insert.tooltip" + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
