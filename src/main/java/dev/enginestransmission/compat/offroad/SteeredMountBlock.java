package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.compat.SteeringHub;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import java.util.Map;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class SteeredMountBlock extends WiredMountBlock {
    /** The eyes on a mount whose wheel is on the north side, 1/16 of a block: at the back above the shaft, and on top. */
    private static final double[][] EYES = new double[][]{{8.0, 13.0, 16.4}, {8.0, 16.4, 14.4}};

    public SteeredMountBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return SteeredMounts.TYPE.get();
    }

    /** An empty hand on the mount's body chooses which way it turns; the wheel's side and the bottom are for the tyre. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction side = hit.getDirection();
        boolean body = side != state.getValue(HORIZONTAL_FACING) && side != Direction.DOWN;
        InteractionResult turned = body ? HubTurning.click(level, pos, player) : null;
        return turned != null ? turned : super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public SimulatedDeviceType<CableEyeDevice> getDevice() {
        return SteeredMounts.DEVICE.get();
    }

    /** The number of the first eye. */
    protected int firstEye() {
        return 0;
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        int first = this.firstEye();
        return Map.of(first, place(EYES[0], state), first + 1, place(EYES[1], state));
    }

    @Nullable
    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        int eye = node - this.firstEye();
        return eye < 0 || eye >= SteeringHub.EYES ? null : place(EYES[eye], state);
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
