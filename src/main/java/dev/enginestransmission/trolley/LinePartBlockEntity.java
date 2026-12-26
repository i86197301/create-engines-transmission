package dev.enginestransmission.trolley;

import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** Remembers the whole fitting it is a part of, so that it needs nothing from the first block, which may be in a chunk not loaded. */
public class LinePartBlockEntity extends SyncedBlockEntity {
    @Nullable
    private Fitting fitting;
    /** What the fitting drops, once this block was the one that got broken. */
    @Nullable
    ItemStack left;
    int lonely;

    public LinePartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public Fitting fitting() {
        return this.fitting;
    }

    /** No fitting that hangs now has it. */
    boolean stray() {
        return this.fitting == null || this.level.isLoaded(this.fitting.master()) && !this.fitting.owns(this.level, this.worldPosition);
    }

    void point(Fitting f) {
        Fitting to = new Fitting(f.master(), f.block().plain(f.state()), f.degrees());
        this.lonely = 0;
        if (!to.equals(this.fitting)) {
            this.fitting = to;
            this.notifyUpdate();
        }
    }

    List<ItemStack> drops() {
        if (this.left != null) {
            return List.of(this.left);
        } else {
            return this.fitting != null && this.level != null && this.fitting.real(this.level) != null
                ? List.of(new ItemStack(this.fitting.block()))
                : List.of();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.fitting != null) {
            BlockPos to = this.fitting.master().subtract(this.worldPosition);
            tag.putIntArray("Master", new int[]{to.getX(), to.getZ()});
            tag.put("Fitting", NbtUtils.writeBlockState(this.fitting.state()));
            tag.putInt("Degrees", this.fitting.degrees());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] to = tag.getIntArray("Master");
        BlockState s = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Fitting"));
        this.fitting = to.length == 2 && s.getBlock() instanceof FittingBlock
            ? new Fitting(this.worldPosition.offset(to[0], 0, to[1]), s, Math.clamp(tag.getInt("Degrees"), -89, 89))
            : null;
        if (this.level != null && this.level.isClientSide) {
            this.requestModelDataUpdate();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8);
        }
    }

    @Override
    public ModelData getModelData() {
        return this.fitting == null ? ModelData.EMPTY : this.fitting.model(this.worldPosition);
    }
}
