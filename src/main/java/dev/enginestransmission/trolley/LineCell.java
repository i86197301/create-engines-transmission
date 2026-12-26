package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.desk.PixelSnap;
import dev.enginestransmission.registry.ETDevices;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What every block of a fitting does alike, its first one and its parts. */
public interface LineCell extends ElectricalDeviceBlock<FittingDevice>, IWrenchable, IProxyHoveringInformation, SpecialBlockItemRequirement {
    VoxelShape FLAT = Block.box(5.0, 6.5, 0.0, 11.0, 12.0, 16.0);

    @Override
    default SimulatedDeviceType<FittingDevice> getDevice() {
        return ETDevices.LINE_FITTING.get();
    }

    @Override
    default Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Fitting f = Fitting.at(level, pos, state);
        return f == null ? Map.of() : f.nodes(pos);
    }

    @Override
    default Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return this.getNodePositions(level, pos, state).get(node);
    }

    @Override
    default MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        Fitting f = Fitting.at(level, pos, state);
        if (f != null) {
            for (FittingLayout.Contact c : f.contacts(pos)) {
                if (c.id() == node) {
                    return Component.translatable("create_engines_transmission.fitting." + c.name());
                }
            }
        }

        return Component.literal("?");
    }

    @Override
    default boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    default float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.12F;
    }

    @Override
    default BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        Fitting f = Fitting.at(level, pos, state);
        return f == null ? pos : f.master();
    }

    @Override
    default InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        return FittingBlock.alter(ctx.getLevel(), ctx.getClickedPos(), ctx.getPlayer(), true);
    }

    /** With Ctrl held Shift means a degree back, not taking the fitting down. */
    @Override
    default InteractionResult onSneakWrenched(BlockState state, UseOnContext ctx) {
        if (ctx.getPlayer() != null && PixelSnap.on(ctx.getPlayer())) {
            FittingBlock.turn(ctx.getLevel(), ctx.getClickedPos(), ctx.getPlayer(), -1);
            return InteractionResult.SUCCESS;
        } else {
            return IWrenchable.super.onSneakWrenched(state, ctx);
        }
    }

    static VoxelShape shape(BlockState state, BlockGetter level, BlockPos pos) {
        Fitting f = Fitting.at(level, pos, state);
        return f == null ? FLAT : f.shape(pos);
    }

    /** Puts the contacts here where the fitting has them now. */
    default void hang(ServerLevel level, BlockPos pos, BlockState state) {
        Fitting f = Fitting.at(level, pos, state);
        if (f != null && (!f.contacts(pos).isEmpty() || !InfrastructureSavedData.load(level).getNodesAt(pos).isEmpty())) {
            this.ensureNodesExist(level, pos, state);
        }
    }

    static void look(BlockState state, Level level, BlockPos pos) {
        Fitting f = level.isClientSide ? null : Fitting.at(level, pos, state);
        if (f != null && level.isLoaded(f.master()) && level.getBlockEntity(f.master()) instanceof FittingBlockEntity be) {
            be.look();
        }
    }

    /** One block of a fitting goes: so do its wires and all the others. */
    static void removed(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        Fitting f = newState.is(state.getBlock()) ? null : Fitting.at(level, pos, state);
        if (!newState.is(state.getBlock()) && level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (InWorldNodeData node : sd.getNodesAt(pos)) {
                for (InWorldNodeConnection c : sd.getConnections(node)) {
                    sd.removeAndDropConnection(c);
                }
            }

            sd.removeNodes(pos);
        }

        if (f != null && level.getBlockEntity(pos) instanceof LinePartBlockEntity be && f.real(level) != null) {
            be.left = new ItemStack(f.block());
        }

        IBE.onRemove(state, level, pos, newState);
        if (f != null && !moved && !FittingBlock.changing) {
            FittingBlock.clear(level, f);
        }
    }
}
