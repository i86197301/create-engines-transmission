package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A mount with wheels on both sides and an electric motor in each: two wires for both instead of a shaft. */
public class DoubleMotorMountBlock extends DoubleWiredMountBlock {
    /** Slantwise out of the upper edges of the two free sides, so that a block beside or above hides none. */
    private static final double[][] CONTACTS = new double[][]{{-0.8, 16.8, 8.0}, {16.8, 16.8, 8.0}};

    public DoubleMotorMountBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected double[][] places() {
        return CONTACTS;
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return DoubleMounts.MOTOR_TYPE.get();
    }

    @Override
    public SimulatedDeviceType<CableEyeDevice> getDevice() {
        return MotorMounts.DEVICE.get();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return false;
    }

    /** It has no shaft, so the shafts beside it do not matter. */
    @Nullable
    @Override
    public Direction getPreferredHorizontalFacing(BlockPlaceContext context) {
        return null;
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return MotorMount.label(node);
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return MotorMount.accessible(level);
    }
}
