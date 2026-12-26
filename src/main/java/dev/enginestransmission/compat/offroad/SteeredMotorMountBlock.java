package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A steered wheel mount with a motor. The motor's contacts come first, the eyes for the cable after them. */
public class SteeredMotorMountBlock extends SteeredMountBlock {
    public SteeredMotorMountBlock(Properties properties) {
        super(properties);
    }

    private static boolean isContact(int node) {
        return node >= 0 && node < MotorMount.CONTACTS;
    }

    @Override
    protected int firstEye() {
        return MotorMount.CONTACTS;
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return MotorMounts.STEERED_TYPE.get();
    }

    @Override
    public SimulatedDeviceType<CableEyeDevice> getDevice() {
        return MotorMounts.DEVICE.get();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return false;
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> all = new HashMap<>(super.getNodePositions(level, pos, state));
        all.putAll(MotorMount.contacts(state));
        return all;
    }

    @Nullable
    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return isContact(node) ? MotorMount.contact(state, node) : super.getNodePosition(level, pos, state, node);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return isContact(node) ? MotorMount.label(node) : super.getNodeLabel(level, pos, state, node);
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return isContact(node) ? MotorMount.accessible(level) : super.isNodeAccessible(level, pos, state, node);
    }
}
