package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.enginestransmission.wire.Tension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WireData.class, remap = false)
public abstract class WireDataMixin {
    @ModifyReturnValue(method = "getSag(D)F", at = @At("RETURN"))
    private float create_engines_transmission$pulledUp(float sag) {
        return Tension.sag((WireData)(Object)this, sag);
    }
}
