package dev.enginestransmission.compat;

import com.george_vi.electroenergetics.config.CEEConfigs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** What a motor controller tells an electric motor. The motor forgets it soon after the controller falls silent. */
public final class MotorOrder {
    private static final String TAG = "EnginesTransmissionPart";
    private static final int KEEP = 5;
    /** How long the order from a saved world holds, ticks: its controller may load later than the motor. */
    private static final int LOADING = 60;
    private float part = -1.0F;
    private double most;
    private long until = -1L;

    public void set(float part, double most, Level level) {
        this.part = part;
        this.most = most;
        this.until = level.getGameTime() + KEEP;
    }

    /** Whether a controller drives the motor now. */
    public boolean given(@Nullable Level level) {
        if (this.part < 0.0F || level == null) {
            return false;
        }

        if (level.isClientSide) {
            return true;
        }

        if (this.until < 0L) {
            this.until = level.getGameTime() + LOADING;
        }

        if (level.getGameTime() > this.until) {
            this.part = -1.0F;
        }

        return this.part >= 0.0F;
    }

    /** The part of the supply's voltage that the motor gets: all of it without a controller. */
    public float part(@Nullable Level level) {
        return this.given(level) ? this.part : 1.0F;
    }

    /** See ControlledMotor. */
    public double supply(@Nullable Level level, double volts) {
        if (!(this.part > 0.0F) || !this.given(level)) {
            return volts;
        }

        // The part may have changed since this voltage was made, so it can't come out higher than the supply.
        double full = Math.abs(volts) / this.part;
        return Math.signum(volts) * Math.max(Math.abs(volts), Math.min(full, this.most));
    }

    /** See ControlledMotor. */
    public double ohms(@Nullable Level level, double ohms) {
        if (!(this.part > 0.0F) || !this.given(level)) {
            return ohms;
        }

        // At a low voltage the same work needs more current, but never more than the motor takes at full load.
        double part = this.part;
        double least = 0.8 * CEEConfigs.server().resistanceValues.motorResistance.get();
        return Math.max(Math.min(ohms, least) * part, ohms * part * part);
    }

    public void write(CompoundTag tag, @Nullable Level level) {
        if (this.given(level)) {
            tag.putFloat(TAG, this.part);
        }
    }

    public void read(CompoundTag tag) {
        this.part = tag.contains(TAG) ? tag.getFloat(TAG) : -1.0F;
        this.until = -1L;
    }
}
