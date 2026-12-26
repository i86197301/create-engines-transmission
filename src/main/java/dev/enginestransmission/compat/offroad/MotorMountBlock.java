package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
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

/** A wheel mount whose wheel an electric motor turns: it needs two wires instead of a shaft. */
public class MotorMountBlock extends WiredMountBlock {
    public MotorMountBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return MotorMounts.TYPE.get();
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
        return MotorMount.contacts(state);
    }

    @Nullable
    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return node < 0 || node >= MotorMount.CONTACTS ? null : MotorMount.contact(state, node);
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
