package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.CEESoundEvents;
import com.george_vi.electroenergetics.content.ElectricHumSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** The hum of a wheel's motor, the same as Electroenergetics' motors have, but quieter: a vehicle has a few of them. */
final class WheelMotorSound {
    private final WheelMotor motor;
    private final BlockPos pos;
    @Nullable
    private ElectricHumSoundInstance hum;
    private float pace;

    WheelMotorSound(WheelMotor motor, BlockPos pos) {
        this.motor = motor;
        this.pos = pos;
    }

    void tick() {
        this.pace = Mth.approach(this.pace, this.motor.pace(), 0.02F);
        if (this.pace >= 0.05F) {
            if (this.hum == null || this.hum.isStopped()) {
                this.hum = new ElectricHumSoundInstance(CEESoundEvents.DC_TRAIN.get(), this.pos);
                Minecraft.getInstance().getSoundManager().play(this.hum);
            } else {
                this.hum.keepAlive();
                this.hum.setVolume(Math.min(0.3F, this.pace * 0.5F));
                this.hum.setPitch(Mth.lerp(this.pace, 0.1F, 2.0F));
            }
        }
    }
}
