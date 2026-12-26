package dev.enginestransmission.trolley;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

public class FittingItem extends BlockItem {
    public FittingItem(Block block, Properties props) {
        super(block, props);
    }

    private FittingBlock fitting() {
        return (FittingBlock)this.getBlock();
    }

    /** Where a click really puts it. */
    public BlockPlaceContext spot(BlockPlaceContext ctx) {
        return ctx;
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        if (ctx.canPlace() && this.fitting().getStateForPlacement(ctx) == null) {
            if (ctx.getPlayer() != null && ctx.getLevel().isClientSide) {
                ctx.getPlayer().displayClientMessage(this.fitting().noRoom().copy().withStyle(ChatFormatting.RED), true);
            }

            return InteractionResult.FAIL;
        } else {
            return super.place(ctx);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tooltip, flag);
        List<Component> about = this.fitting().about();
        tooltip.add(about.get(0));
        String kind = this.getBlock() instanceof SupportBlock
            ? "line_support"
            : (this.getBlock() instanceof SwitchBlock ? "line_switch" : (this.getBlock() instanceof CurveBlock ? "line_curve" : "line_crossing"));
        tooltip.add(Component.translatable("block.create_engines_transmission." + kind + ".tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(about.get(1));
        tooltip.add(Component.translatable("create_engines_transmission.fitting.change_angle").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.fitting.change_angle_fast").withStyle(ChatFormatting.DARK_GRAY));
    }
}
