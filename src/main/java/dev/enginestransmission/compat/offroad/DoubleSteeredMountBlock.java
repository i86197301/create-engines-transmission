package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.cable.ThrottleCable;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A mount with wheels on both sides that a steering wheel turns through a cable. The shaft goes through it as through the usual double one. */
public class DoubleSteeredMountBlock extends DoubleWiredMountBlock {
    /** The eyes: one above the shaft on each side that it comes out of. SteeringHub.EYES of them. */
    private static final double[][] EYES = new double[][]{{-0.4, 13.0, 8.0}, {16.4, 13.0, 8.0}};

    public DoubleSteeredMountBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected double[][] places() {
        return EYES;
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return DoubleMounts.STEERED_TYPE.get();
    }

    @Override
    public SimulatedDeviceType<CableEyeDevice> getDevice() {
        return SteeredMounts.DEVICE.get();
    }

    /** An empty hand on the mount's body chooses which way it turns; the wheels' sides and the bottom are for the tyres. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction side = hit.getDirection();
        boolean body = side.getAxis() != state.getValue(HORIZONTAL_FACING).getAxis() && side != Direction.DOWN;
        InteractionResult turned = body ? HubTurning.click(level, pos, player) : null;
        return turned != null ? turned : super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return Component.translatable("create_engines_transmission.steered_mount.eye");
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.2F;
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return ThrottleCable.holdingCable(level);
    }
}
