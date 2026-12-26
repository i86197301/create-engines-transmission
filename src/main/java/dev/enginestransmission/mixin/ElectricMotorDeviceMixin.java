package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.electric_motor.ElectricMotorBlockEntity;
import com.george_vi.electroenergetics.content.electric_motor.ElectricMotorDevice;
import dev.enginestransmission.compat.ControlledMotor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The controller lowers the voltage of the motor, and its mixin the speed. The motor itself works out its strength from the voltage behind
 * the controller, so that it pulls away as strongly at a low voltage as at the full one.
 */
@Mixin(value = ElectricMotorDevice.class, remap = false)
public abstract class ElectricMotorDeviceMixin {
    @Shadow
    public ElectricMotorBlockEntity be;

    @ModifyArg(
        method = "preTick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/george_vi/electroenergetics/simulation/BridgeCollector$Builder;resistor(IID)Lcom/george_vi/electroenergetics/simulation/BridgeCollector$Builder;"
        ),
        index = 2
    )
    private double create_engines_transmission$ohms(double ohms) {
        return this.be instanceof ControlledMotor motor ? motor.engines_transmission$ohms(ohms) : ohms;
    }

    @ModifyArg(
        method = "postTick",
        at = @At(value = "INVOKE", target = "Lcom/george_vi/electroenergetics/foundation/RMSHolder;add(D)V"),
        index = 0
    )
    private double create_engines_transmission$supply(double volts) {
        return this.be instanceof ControlledMotor motor ? motor.engines_transmission$supply(volts) : volts;
    }
}
