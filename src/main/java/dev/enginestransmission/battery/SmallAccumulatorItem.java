package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorStack;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.phys.Vec3;

public class SmallAccumulatorItem extends BlockItem {
    public final int volts;

    public SmallAccumulatorItem(SmallAccumulatorBlock block, int volts, Properties props) {
        super(block, props);
        this.volts = volts;
    }

    @Override
    public String getDescriptionId() {
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        BlockState state = level.getBlockState(pos);
        if (state.is(this.getBlock()) && !state.getValue(AccumulatorBlock.STACK).isDouble()) {
            this.stack(context, level, pos, state, context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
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

        boolean move = opposite ? clickedOnRight ^ roll : !clickedOnRight ^ !roll;
        int old = level.getBlockEntity(pos) instanceof BigAccumulatorBlockEntity a ? a.cellVolts(1) : this.volts;
        BlockState ns = state.setValue(AccumulatorBlock.STACK, opposite ? AccumulatorStack.DOUBLE_OPPOSITE : AccumulatorStack.DOUBLE_PARALLEL)
            .setValue(AccumulatorBlock.FLIP, newFlip);
        level.setBlockAndUpdate(pos, ns);
        if (level.getBlockEntity(pos) instanceof BigAccumulatorBlockEntity a) {
            if (move) {
                a.setCellVolts(this.volts, old);
            } else {
                a.setCellVolts(old, this.volts);
            }
        }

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
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player, ItemStack stack, BlockState state) {
        boolean r = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        if (level.getBlockEntity(pos) instanceof BigAccumulatorBlockEntity a) {
            a.setCellVolts(this.volts, this.volts);
        }

        return r;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(
            Component.translatable("create_engines_transmission.accumulator.tooltip", this.volts, String.format("%.0f", Accumulators.ampHours(this.volts, 1)))
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.small_accumulator.tooltip2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
