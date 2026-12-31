package dev.enginestransmission.power;

import net.minecraft.util.Mth;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A part of the mod's own shaft line. It has a speed of its own, {@link #PER_CREATE} times that of Create and without its limit. A reducer at
 * its end turns it and carries the load of everything on it.
 */
public abstract class TurningBlockEntity extends SmartBlockEntity {
    /** One turn of Create is that many of the mod's own. */
    public static final int PER_CREATE = 60;
    /** Degrees in a tick for one RPM. */
    private static final float DEGREES = 0.3F;
    /** Faster than this no single picture can show it, degrees in a tick: from here on it is drawn as a blur. */
    private static final float FASTEST_SEEN = 110.0F;
    private static final int COASTS = 12;
    private float rpm;
    private long driven = -1000L;

    protected TurningBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public abstract Axis axis();

    /** What it takes from the line at this speed, watts. */
    public abstract double demand(double rpm);

    /** The mod's own turns a minute, below 0 = the other way. */
    public float rpm() {
        return this.rpm;
    }

    public boolean turning() {
        return this.rpm != 0.0F;
    }

    void drive(float rpm) {
        this.driven = this.level.getGameTime();
        this.turn(rpm);
    }

    private void turn(float rpm) {
        if (this.rpm != rpm) {
            this.rpm = rpm;
            this.sendData();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && !this.level.isClientSide && this.rpm != 0.0F) {
            long since = this.level.getGameTime() - this.driven;
            if (since > COASTS || since < 0L) {
                this.turn(0.0F);
            }
        }
    }

    /** How far it is turned right now, degrees. The same for every part of a line. */
    public float angle() {
        return angle(this.rpm);
    }

    /** Whether it turns too fast for the eye. */
    public static boolean blurred(float rpm) {
        return Math.abs(rpm) * DEGREES > FASTEST_SEEN;
    }

    static float angle(float rpm) {
        return rpm == 0.0F ? 0.0F : AnimationTickHolder.getRenderTime() * Mth.clamp(rpm * DEGREES, -FASTEST_SEEN, FASTEST_SEEN) % 360.0F;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Rpm", this.rpm);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            this.rpm = tag.getFloat("Rpm");
        }
    }
}
