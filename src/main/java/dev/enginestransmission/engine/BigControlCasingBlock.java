package dev.enginestransmission.engine;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.electric.StarterDevice;
import dev.enginestransmission.registry.ETDevices;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.Vec3;

public class BigControlCasingBlock extends BigCasingBlock implements ElectricalDeviceBlock<StarterDevice> {
    public BigControlCasingBlock(Properties props) {
        super(props);
    }

    public static boolean isStarter(BlockState s) {
        return s.getValue(CELL) == 0 && s.getValue(GX) == 0 && s.getValue(GY) == 0;
    }

    public static boolean isGovernor(BlockState s) {
        return s.getValue(CELL) == 0 && s.getValue(GX) == 1 && s.getValue(GY) == 1;
    }

    @Override
    public SimulatedDeviceType<StarterDevice> getDevice() {
        return ETDevices.STARTER.get();
    }

    private boolean has(BlockState state, int node) {
        return node == 5 ? isGovernor(state) : node >= 0 && node < 5 && isStarter(state);
    }

    private Vec3 node(Level level, BlockPos pos, BlockState state, int node) {
        EngineType type = EngineBlock.typeAt(level, pos);
        if (type != null && type.big && this.has(state, node)) {
            float[] t = type.terminals();
            return EngineBlock.toBlock(
                t[node * 3] - (state.getValue(GX) - 1) * 16,
                t[node * 3 + 1] - state.getValue(GY) * 16,
                t[node * 3 + 2] - state.getValue(CELL) * 16,
                state.getValue(FACING)
            );
        } else {
            return null;
        }
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();

        for (int i = 0; i <= 5; i++) {
            Vec3 v = this.node(level, pos, state, i);
            if (v != null) {
                out.put(i, v);
            }
        }

        return out;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return this.node(level, pos, state, node);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return EngineBlock.nodeLabel(node);
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return node == 5 == ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.1F;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 2);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (!this.getNodePositions(level, pos, state).isEmpty()) {
            this.ensureNodesExist(level, pos, state);
        }
    }
}
