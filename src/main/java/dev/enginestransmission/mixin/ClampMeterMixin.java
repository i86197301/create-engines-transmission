package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.content.clamp_meter.ClampMeterItem;
import com.george_vi.electroenergetics.content.linemans_stick.LinemansStickItem;
import com.george_vi.electroenergetics.content.wire.interaction.WireInteractionHandler;
import dev.enginestransmission.client.WireCurrent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = {ClampMeterItem.class, LinemansStickItem.class}, remap = false)
public abstract class ClampMeterMixin {
    @ModifyVariable(method = "setMetering", at = @At("HEAD"), argsOnly = true)
    private float create_engines_transmission$here(float amperage) {
        return WireCurrent.at(WireInteractionHandler.targetedPoint, amperage);
    }
}
