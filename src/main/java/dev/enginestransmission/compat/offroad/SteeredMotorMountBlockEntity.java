package dev.enginestransmission.compat.offroad;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/** A steered wheel mount with a motor. MotorMountBlockEntity is the same for a straight one. */
public class SteeredMotorMountBlockEntity extends SteeredMountBlockEntity implements MotorMount {
    /** Made in addBehaviours, which the parent's constructor calls: it must not be set here again. */
    private WheelMotor motor;
    @Nullable
    private Runnable sound;

    public SteeredMotorMountBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public WheelMotor motor() {
        return this.motor;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        this.motor = new WheelMotor(this, 1);
        behaviours.add(this.motor.setting());
    }

    @Override
    public int firstEye() {
        return CONTACTS;
    }

    /** What pushes the vehicle and spins the wheel. */
    @Override
    public float getSpeed() {
        return this.level != null && this.level.tickRateManager().isFrozen() ? 0.0F : this.motor.speed();
    }

    @Override
    public void tick() {
        this.motor.tick();
        super.tick();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void tickAudio() {
        if (this.sound == null) {
            this.sound = new WheelMotorSound(this.motor, this.worldPosition)::tick;
        }

        this.sound.run();
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.motor.write(tag, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.motor.read(tag, clientPacket);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        this.motor.describe(tooltip);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }
}
