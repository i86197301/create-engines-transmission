package dev.enginestransmission.compat.offroad;

import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class WiredMountBlockEntity extends WheelMountBlockEntity {
    private boolean settled;

    protected WiredMountBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    double yaw(float pt) {
        return this.getLerpedYaw(pt);
    }

    @Override
    public void tick() {
        super.tick();
        // Also gives the eyes to mounts that were placed before they had any.
        if (!this.settled && this.level instanceof ServerLevel sl && this.getBlockState().getBlock() instanceof WiredMountBlock b) {
            this.settled = true;
            b.ensureNodesExist(sl, this.worldPosition, this.getBlockState());
        }
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        this.settled = false;
    }
}
