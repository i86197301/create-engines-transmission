package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesBlockEntity;
import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesDevice;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import dev.enginestransmission.compat.LineBrushes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the brushes how many amperes the grid takes, for the goggles. */
@Mixin(value = AlternatorBrushesDevice.class, remap = false)
public abstract class AlternatorBrushesDeviceMixin {
    @Shadow
    public AlternatorBrushesBlockEntity be;

    @Inject(method = "postTick", at = @At("TAIL"))
    private void engines_transmission$amps(SimulationResults results, CallbackInfo ci) {
        if (this.be instanceof LineBrushes b) {
            b.engines_transmission$brushes().amps(results.getCurrentThrough(this.be.getBlockPos(), 0, 1));
        }
    }
}
