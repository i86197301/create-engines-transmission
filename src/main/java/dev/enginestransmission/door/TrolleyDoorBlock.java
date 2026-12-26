package dev.enginestransmission.door;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlockEntity;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.util.Turn;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class TrolleyDoorBlock extends SlidingDoorBlock implements ElectricalDeviceBlock<DoorDevice> {
    private static final int NEAR = 16;
    public static final int PLUS = 0;
    public static final int MINUS = 1;
    /** The contacts on the hinge edge of the upper half, 1/16 of a block, on a door that faces east with its hinge on the left. */
    public static final double CONTACT_X = 1.85;
    public static final double CONTACT_Z = 1.0;
    public static final double PLUS_Y = 14.3;
    public static final double MINUS_Y = 10.8;
    public TrolleyDoorBlock(Properties props) {
        super(props, TRAIN_SET_TYPE.get(), true);
    }

    @Override
    public BlockEntityType<? extends SlidingDoorBlockEntity> getBlockEntityType() {
        return ETBlockEntities.TROLLEY_DOOR.get();
    }

    public static boolean hasContacts(BlockState state) {
        return state.getBlock() instanceof TrolleyDoorBlock && state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** Quarters clockwise from a door that faces east. */
    public static int quarters(BlockState state) {
        return state.getValue(FACING).get2DDataValue() + 1;
    }

    @Override
    public SimulatedDeviceType<DoorDevice> getDevice() {
        return ETDevices.TROLLEY_DOOR.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        return hasContacts(state)
            ? Map.of(PLUS, this.getNodePosition(level, pos, state, PLUS), MINUS, this.getNodePosition(level, pos, state, MINUS))
            : Map.of();
    }

    @Nullable
    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        if (!hasContacts(state) || node != PLUS && node != MINUS) {
            return null;
        }

        double z = state.getValue(HINGE) == DoorHingeSide.LEFT ? CONTACT_Z : 16.0 - CONTACT_Z;
        return Turn.place(CONTACT_X, node == PLUS ? PLUS_Y : MINUS_Y, z, quarters(state));
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return Component.translatable("create_engines_transmission.trolley_door." + (node == PLUS ? "plus" : "minus"));
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.17F;
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this) && level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (InWorldNodeData node : sd.getNodesAt(pos)) {
                for (InWorldNodeConnection c : sd.getConnections(node)) {
                    sd.removeAndDropConnection(c);
                }
            }

            sd.removeNodes(pos);
        }

        super.onRemove(state, level, pos, newState, moved);
    }

    private static List<TrolleyDoorBlockEntity> around(Level level, BlockPos from) {
        Object body = SableCompanion.INSTANCE.getContaining(level, from);
        List<TrolleyDoorBlockEntity> out = new ArrayList<>();

        for (TrolleyDoorBlockEntity be : TrolleyDoorBlockEntity.LOADED.in(level)) {
            if (SableCompanion.INSTANCE.getContaining(level, be.getBlockPos()) == body && (body != null || be.getBlockPos().closerThan(from, 16.0))) {
                out.add(be);
            }
        }

        return out;
    }

    public static int look(Level level, BlockPos from) {
        int n = -1;

        for (TrolleyDoorBlockEntity be : around(level, from)) {
            n = Math.max(n, SlidingDoorBlockEntity.isOpen(be.getBlockState()) ? 1 : 0);
        }

        return n;
    }

    public static int setAll(Level level, BlockPos from, boolean open) {
        List<TrolleyDoorBlockEntity> all = around(level, from);

        for (TrolleyDoorBlockEntity be : all) {
            BlockState s = level.getBlockState(be.getBlockPos());
            if (s.getBlock() instanceof TrolleyDoorBlock door) {
                door.setOpen(null, level, s, be.getBlockPos(), open);
            }
        }

        return all.size();
    }
}
