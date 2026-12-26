package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class WireClipBlock extends Block implements IBE<WireClipBlockEntity>, ElectricalDeviceBlock<WireClipDevice>, IWrenchable, SpecialBlockItemRequirement {
    private static final double HALF = 0.10625;

    public WireClipBlock(Properties props) {
        super(props);
    }

    @Nullable
    private static WireClipBlockEntity clips(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WireClipBlockEntity be ? be : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        WireClipBlockEntity be = clips(level, pos);
        if (be != null && !be.points().isEmpty()) {
            VoxelShape out = Shapes.empty();

            for (WireClipBlockEntity.Point p : be.points().values()) {
                Vec3 c = p.at();
                out = Shapes.or(out, Shapes.box(c.x - 0.10625, c.y - 0.10625, c.z - 0.10625, c.x + 0.10625, c.y + 0.10625, c.z + 0.10625));
            }

            return out;
        } else {
            return Block.box(6.0, 6.0, 6.0, 10.0, 10.0, 10.0);
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        WireClipBlockEntity be = clips(level, pos);
        if (be != null && be.points().size() >= 2) {
            HitResult hit = player.pick(player.blockInteractionRange() + 1.0, 1.0F, false);
            int id = be.near(hit.getLocation(), 0.5);
            if (id < 0) {
                return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
            }

            if (!level.isClientSide) {
                be.remove(id);
            }

            return false;
        } else {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return ItemRequirement.NONE;
    }

    @Override
    public SimulatedDeviceType<WireClipDevice> getDevice() {
        return ETDevices.WIRE_CLIP.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();
        WireClipBlockEntity be = clips(level, pos);
        if (be != null) {
            be.points().forEach((id, p) -> out.put(id, p.at()));
        }

        return out;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        WireClipBlockEntity be = clips(level, pos);
        WireClipBlockEntity.Point p = be == null ? null : be.points().get(node);
        return p == null ? null : p.at();
    }

    @Override
    public boolean canSelfConnect(Level level, BlockPos pos, BlockState state, int a, int b) {
        return true;
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return Component.translatable("create_engines_transmission.wire.clip");
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.16F;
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
        this.ensureNodesExist(level, pos, state);
    }

    @Override
    public void ensureNodesExist(ServerLevel level, BlockPos pos, BlockState state) {
        if (clips(level, pos) != null) {
            ElectricalDeviceBlock.super.ensureNodesExist(level, pos, state);
        }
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

        IBE.onRemove(state, level, pos, newState);
    }

    static boolean used(ServerLevel level, BlockPos pos, int id) {
        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
        InWorldNode n = new InWorldNode(id, pos);
        return sd.getNodeData(n) != null && !sd.getConnections(n).isEmpty();
    }

    @Override
    public Class<WireClipBlockEntity> getBlockEntityClass() {
        return WireClipBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WireClipBlockEntity> getBlockEntityType() {
        return ETBlockEntities.WIRE_CLIP.get();
    }
}
