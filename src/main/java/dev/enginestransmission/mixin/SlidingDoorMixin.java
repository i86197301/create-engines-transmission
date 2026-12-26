package dev.enginestransmission.mixin;

import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlockEntity;
import dev.enginestransmission.door.TrolleyDoorBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Create moves all its doors at one speed; the trolleybus door has its own, by the voltage. */
@Mixin(SlidingDoorBlockEntity.class)
public abstract class SlidingDoorMixin {
    @ModifyArg(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/createmod/catnip/animation/LerpedFloat;chase(DDLnet/createmod/catnip/animation/LerpedFloat$Chaser;)Lnet/createmod/catnip/animation/LerpedFloat;"
        ),
        index = 1
    )
    private double engines_transmission$speed(double usual) {
        return (Object)this instanceof TrolleyDoorBlockEntity door ? door.speed() : usual;
    }
}
