package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import dev.enginestransmission.registry.ETComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A carrying cable: from a support to the wire, and on to the next support. The steps: {@link CableWork}. */
public class CarryingCableItem extends Item {
    public CarryingCableItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        Level level = ctx.getLevel();
        if (player == null || ctx.getHand() != InteractionHand.MAIN_HAND || !player.mayBuild()) {
            return InteractionResult.PASS;
        }

        if (player.isShiftKeyDown()) {
            return CableWork.cancel(player, stack) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
        }

        InWorldNode node = CableWork.contact(level, ctx.getClickedPos(), ctx.getClickLocation());
        if (level instanceof ServerLevel sl) {
            if (node == null) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.tension.cable.no_contact"), true);
            } else {
                CableWork.onHolder(sl, player, stack, node);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return player.isShiftKeyDown() && CableWork.cancel(player, stack)
            ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
            : InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ETComponents.CABLE_WORK.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.tension.cable").withStyle(ChatFormatting.GRAY));
        for (String key : new String[]{"cable.steps", "cable.far", "cable.again", "take_cable"}) {
            tooltip.add(Component.translatable("create_engines_transmission.tension." + key).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
