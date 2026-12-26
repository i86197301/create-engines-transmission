package dev.enginestransmission.trolley;

import dev.enginestransmission.registry.ETItems;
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

public class PoleSectionItem extends Item {
    public static final int LONGEST = 3;
    /** How many blocks it adds to a pole. */
    public final int blocks;

    public PoleSectionItem(int blocks, Properties properties) {
        super(properties);
        this.blocks = blocks;
    }

    public static Item of(int blocks) {
        return ETItems.POLE_SECTIONS.get(blocks - 1).get();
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
        String problem = be.addSection(pole, ((PoleSectionItem)stack.getItem()).blocks);
        done(be, pole, player, problem);
        if (problem == null && (player == null || !player.getAbilities().instabuild)) {
            stack.shrink(1);
        }
    }

    public static void take(TrolleyBaseBlockEntity be, int pole, Player player) {
        TrolleyPole p = be.poles[pole];
        int blocks = p.sections() == 0 ? 0 : p.section(p.sections() - 1);
        String problem = be.takeSection(pole);
        done(be, pole, player, problem);
        if (problem == null && !player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(new ItemStack(of(blocks)));
        }
    }

    private static void done(TrolleyBaseBlockEntity be, int pole, Player player, String problem) {
        if (problem == null) {
            be.getLevel().playSound((Player)null, be.getBlockPos(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
        }

        if (player != null) {
            player.displayClientMessage(
                problem == null
                    ? be.lengthOf(pole)
                    : Component.translatable(
                        "create_engines_transmission.trolley.section." + problem, be.poleName(pole), (int)Math.floor(TrolleyLimits.get().longest())
                    ),
                true
            );
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 1; i <= 2; i++) {
            tooltip.add(Component.translatable("create_engines_transmission.trolley.section.tooltip" + i, this.blocks).withStyle(ChatFormatting.GRAY));
        }
    }
}
