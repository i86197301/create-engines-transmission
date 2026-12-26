package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorStack;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import dev.enginestransmission.registry.ETBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.phys.Vec3;

public class BigAccumulatorItem extends BlockItem {
    private final BigAccumulatorBlock block;

    public BigAccumulatorItem(BigAccumulatorBlock block, Properties props) {
        super(block, props);
        this.block = block;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        BlockState state = level.getBlockState(pos);
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        if (state.is(ETBlocks.TALL_ACCUMULATOR_BASE.get())) {
            pos = TallAccumulatorBaseBlock.headPos(pos, state);
            state = level.getBlockState(pos);
        }

        if (state.is(this.block) && !state.getValue(AccumulatorBlock.STACK).isDouble()) {
            this.stack(context, level, pos, state, local);
            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            return super.useOn(context);
        }
    }

    private void stack(UseOnContext context, Level level, BlockPos pos, BlockState state, Vec3 local) {
        Player player = context.getPlayer();
        Direction facing = state.getValue(AccumulatorBlock.FACING);
        boolean roll = state.getValue(AccumulatorBlock.ROLL);
        boolean flip = state.getValue(AccumulatorBlock.FLIP);
        boolean clickedOnRight = AccumulatorBlock.clickedOnFirst(roll, facing, local);
        boolean clickedOnUpper = AccumulatorBlock.clickedOnFirst(!roll, facing, local);
        boolean newFlip = flip;
        boolean opposite = clickedOnUpper != flip;
        if (opposite) {
            newFlip = clickedOnRight ^ flip ^ !roll;
        }

        BlockState ns = state.setValue(AccumulatorBlock.STACK, opposite ? AccumulatorStack.DOUBLE_OPPOSITE : AccumulatorStack.DOUBLE_PARALLEL)
            .setValue(AccumulatorBlock.FLIP, newFlip);
        level.setBlockAndUpdate(pos, ns);
        SoundType st = ns.getSoundType(level, pos, player);
        level.playSound(player, pos, st.getPlaceSound(), SoundSource.BLOCKS, (st.getVolume() + 1.0F) / 2.0F, st.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, Context.of(player, ns));
        context.getItemInHand().consume(1, player);
        if (level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);
            BigAccumulatorDevice device = sd.deviceSD.getDevice(pos, BigAccumulatorDevice.class);
            if (device != null) {
                device.cell2Charge = 0.0;
            }

            boolean move = opposite ? clickedOnRight ^ roll : !clickedOnRight ^ !roll;
            if (move) {
                sd.migrateConnections(new InWorldNode(0, pos), new InWorldNode(2, pos));
                sd.migrateConnections(new InWorldNode(1, pos), new InWorldNode(3, pos));
                if (device != null) {
                    device.cell2Charge = device.cell1Charge;
                    device.cell1Charge = 0.0;
                }
            }
        }
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
        if (!this.block.tall) {
            return super.placeBlock(ctx, state);
        } else {
            Level level = ctx.getLevel();
            BlockPos base = ctx.getClickedPos();
            Direction facing = state.getValue(AccumulatorBlock.FACING);
            BlockPos head = base.relative(facing);
            if (level.getBlockState(head).canBeReplaced(BlockPlaceContext.at(ctx, head, facing))
                && level.isInWorldBounds(head)
                && level.getWorldBorder().isWithinBounds(head)) {
                BlockState baseState = ETBlocks.TALL_ACCUMULATOR_BASE.get().defaultBlockState().setValue(TallAccumulatorBaseBlock.FACING, facing);
                return !level.setBlock(base, baseState, 11) ? false : level.setBlock(head, state, 11);
            } else {
                return false;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
            Component.translatable(
                    "create_engines_transmission.accumulator.tooltip",
                    this.block.volts,
                    String.format("%.0f", Accumulators.ampHours(this.block.volts, this.block.size()))
                )
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.accumulator.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
