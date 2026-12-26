package dev.enginestransmission.mixin;

import com.george_vi.electroenergetics.foundation.nodes.Node;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.infrastructure.ConnectionEntry;
import com.george_vi.electroenergetics.simulation.infrastructure.WireLifetimeModule;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.enginestransmission.cable.PowerWire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WireLifetimeModule.class, remap = false)
public abstract class WireLifetimeMixin {
    @WrapOperation(method = "finishSimulation", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D", ordinal = 0))
    private double create_engines_transmission$warming(double current, double most, Operation<Double> min, @Local WireType type) {
        return min.call(current, PowerWire.is(type) ? PowerWire.WARMING_AMPS : most);
    }

    /**
     * CEE remembers the numbers of the contacts and does not look whether they are still theirs. For a while after any change in the net it
     * takes the voltage of other contacts, and a wire that can take so much current would burn out from that at once.
     */
    @WrapOperation(
        method = "finishSimulation",
        at = @At(
            value = "INVOKE",
            target = "Lcom/george_vi/electroenergetics/simulation/infrastructure/ConnectionEntry;getVoltageOnWire(Lcom/george_vi/electroenergetics/simulation/SimulationResults;Lcom/george_vi/electroenergetics/foundation/nodes/Node;Lcom/george_vi/electroenergetics/foundation/nodes/Node;)D"
        )
    )
    private double create_engines_transmission$ownVoltage(
        ConnectionEntry wire, SimulationResults results, Node a, Node b, Operation<Double> voltage, @Local WireType type
    ) {
        return PowerWire.is(type) ? Math.abs(results.getVoltageAt(a, b)) : voltage.call(wire, results, a, b);
    }
}
