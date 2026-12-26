package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.electric_motor.ElectricMotorBlockEntity;
import com.george_vi.electroenergetics.foundation.RMSHolder;
import com.george_vi.electroenergetics.foundation.scroll_value.KineticUnlockableScrollValueBehaviour;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.enginestransmission.compat.ControlledMotor;
import dev.enginestransmission.compat.MotorOrder;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ElectricMotorBlockEntity.class, remap = false)
public abstract class ElectricMotorMixin implements ControlledMotor {
    @Shadow
    RMSHolder averageVoltage;
    @Shadow
    protected KineticUnlockableScrollValueBehaviour generatedSpeed;
    @Unique
    private final MotorOrder engines_transmission$order = new MotorOrder();

    @Override
    public void engines_transmission$run(float part, double most, @Nullable Direction to) {
        Level level = ((BlockEntity)(Object)this).getLevel();
        if (level != null) {
            this.engines_transmission$order.set(part, most, level);
        }
    }

    @Override
    public double engines_transmission$supply(double volts) {
        return this.engines_transmission$order.supply(((BlockEntity)(Object)this).getLevel(), volts);
    }

    @Override
    public double engines_transmission$ohms(double ohms) {
        return this.engines_transmission$order.ohms(((BlockEntity)(Object)this).getLevel(), ohms);
    }

    /**
     * Stops the motor together with everything it turns. Once in a while Create checks the speed of its blocks by itself, and when the motor
     * loses its voltage in that very tick, only the motor stops. The wheels go on turning, and would break it as soon as it runs again.
     */
    @Inject(method = "tick", at = @At("HEAD"))
    private void engines_transmission$stopWhole(CallbackInfo ci) {
        ElectricMotorBlockEntity motor = (ElectricMotorBlockEntity)(Object)this;
        Level level = motor.getLevel();
        if (level != null && !level.isClientSide && !motor.hasSource() && motor.getTheoreticalSpeed() != 0.0F && motor.getGeneratedSpeed() == 0.0F) {
            motor.updateGeneratedRotation();
        }
    }

    @ModifyReturnValue(method = "calculateMotorSpeed", at = @At("RETURN"))
    private float engines_transmission$speed(float rpm) {
        Level level = ((BlockEntity)(Object)this).getLevel();
        return rpm != 0.0F && this.engines_transmission$order.given(level)
            ? rpm * this.engines_transmission$order.part(level) * (!this.generatedSpeed.isUnlocked() && this.averageVoltage.getSigned() < 0.0 ? -1 : 1)
            : rpm;
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void engines_transmission$write(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.engines_transmission$order.write(tag, ((BlockEntity)(Object)this).getLevel());
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void engines_transmission$read(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.engines_transmission$order.read(tag);
    }
}
