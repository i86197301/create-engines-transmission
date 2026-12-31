package dev.enginestransmission.power;

import dev.enginestransmission.registry.ETBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** How many wires a coil has. Every block of it knows, so that it does not matter which one is broken. */
public class StatorCoilBlockEntity extends BlockEntity {
    private int wires;

    public StatorCoilBlockEntity(BlockPos pos, BlockState state) {
        super(ETBlockEntities.STATOR_COIL.get(), pos, state);
    }

    /** In the first builds of 0.4.0 the block state alone knew, and there were 8 at most. */
    int wires() {
        return this.wires > 0 ? this.wires : this.getBlockState().getValue(StatorCoilBlock.WIRES);
    }

    void set(int wires) {
        this.wires = wires;
        this.setChanged();
        this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Wires", this.wires);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, Provider registries) {
        super.loadAdditional(tag, registries);
        this.wires = tag.getInt("Wires");
    }

    @Override
    public CompoundTag getUpdateTag(Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
