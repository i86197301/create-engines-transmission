package dev.enginestransmission.seat;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.Reverser;
import dev.enginestransmission.util.Loaded;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A driver's seat with a reverser on its console. A seat without one has no block entity. */
public class DriverSeatBlockEntity extends SmartBlockEntity {
    /** How far from the desk the seat may be, blocks. */
    private static final double REACH = 4.5;
    private static final Loaded<DriverSeatBlockEntity> LOADED = new Loaded<>();
    public final Reverser reverser = new Reverser(this, this::drives);
    private boolean loaded;

    public DriverSeatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    /** The reverser on the nearest seat by this desk, on the same vehicle. */
    @Nullable
    public static Reverser reverserNear(DeskBlockEntity desk) {
        if (desk.getLevel() == null) {
            return null;
        }

        Object body = SableCompanion.INSTANCE.getContaining(desk.getLevel(), desk.getBlockPos());
        DriverSeatBlockEntity best = null;
        double least = REACH * REACH;

        for (DriverSeatBlockEntity s : LOADED.in(desk.getLevel())) {
            for (DeskBlockEntity d : desk.row()) {
                double far = s.worldPosition.distSqr(d.getBlockPos());
                if (far < least && SableCompanion.INSTANCE.getContaining(desk.getLevel(), s.worldPosition) == body) {
                    least = far;
                    best = s;
                }
            }
        }

        return best == null ? null : best.reverser;
    }

    private boolean drives() {
        if (this.level != null) {
            for (DeskBlockEntity d : DeskBlockEntity.all(this.level)) {
                if (d.getBlockPos().distSqr(this.worldPosition) < 400.0 && d.drivenBy(this.reverser)) {
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null) {
            if (!this.getBlockState().getValue(DriverSeatBlock.REVERSER)) {
                // Taken off: the client learns of it here.
                this.level.removeBlockEntity(this.worldPosition);
                return;
            }

            if (!this.loaded) {
                this.loaded = true;
                LOADED.add(this.level, this);
            }

            if (this.level.isClientSide) {
                this.reverser.clientTick();
            }
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.gone();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.gone();
    }

    private void gone() {
        LOADED.remove(this.level, this);
        this.loaded = false;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.reverser.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.reverser.read(tag);
    }
}
