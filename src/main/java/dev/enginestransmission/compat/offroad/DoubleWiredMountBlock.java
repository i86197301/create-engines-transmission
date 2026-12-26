package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A mount with wheels on both sides that something is hooked onto, as WiredMountBlock is for one wheel. */
public abstract class DoubleWiredMountBlock extends DoubleMountBlock implements ElectricalDeviceBlock<CableEyeDevice> {
    protected DoubleWiredMountBlock(Properties properties) {
        super(properties);
    }

    /** Where its nodes are, from number 0 on, when the wheels are on the north and south sides, 1/16 of a block. */
    protected abstract double[][] places();

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> all = new HashMap<>();

        for (int i = 0; i < this.places().length; i++) {
            all.put(i, WiredMountBlock.place(this.places()[i], state));
        }

        return all;
    }

    @Nullable
    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return node < 0 || node >= this.places().length ? null : WiredMountBlock.place(this.places()[node], state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this)) {
            WiredMountBlock.unhook(level, pos);
        }

        super.onRemove(state, level, pos, newState, moved);
    }
}
