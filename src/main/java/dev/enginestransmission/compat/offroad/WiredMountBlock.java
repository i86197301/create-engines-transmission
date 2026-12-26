package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import dev.enginestransmission.util.Turn;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wheel mount that something is hooked onto: a steering cable or the wires of its motor. */
public abstract class WiredMountBlock extends WheelMountBlock implements ElectricalDeviceBlock<CableEyeDevice> {
    protected WiredMountBlock(Properties properties) {
        super(properties);
    }

    /** A place given for a mount whose wheel is on the north side, 1/16 of a block. */
    static Vec3 place(double[] at, BlockState state) {
        return Turn.place(at[0], at[1], at[2], state.getValue(HORIZONTAL_FACING).get2DDataValue() + 2);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, Builder params) {
        return List.of(new ItemStack(this));
    }

    /** Only the mount: the block entity adds the tyre. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return new ItemRequirement(ItemUseType.CONSUME, new ItemStack(this));
    }

    /** Takes off and drops all that is hooked onto a block that goes away. */
    static void unhook(Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (InWorldNodeData node : sd.getNodesAt(pos)) {
                for (InWorldNodeConnection c : sd.getConnections(node)) {
                    sd.removeAndDropConnection(c);
                }
            }

            sd.removeNodes(pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this)) {
            unhook(level, pos);
        }

        super.onRemove(state, level, pos, newState, moved);
    }
}
