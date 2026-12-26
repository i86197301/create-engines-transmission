package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.client.WireVisual;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import dev.enginestransmission.wire.Tension;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Wires are laid out anew only when their ends move. One that is being pulled up needs it every frame, and once more when it is up. */
@Mixin(value = WireVisual.class, remap = false)
public abstract class WireVisualMixin {
    @Shadow
    @Final
    private WireData wireData;
    @Unique
    private boolean create_engines_transmission$moved;

    @ModifyVariable(method = "recreateInstances", at = @At("HEAD"), argsOnly = true)
    private boolean create_engines_transmission$anew(boolean anew) {
        boolean moves = Tension.moves(this.wireData);
        boolean last = this.create_engines_transmission$moved;
        this.create_engines_transmission$moved = moves;
        return anew || moves || last;
    }
}
