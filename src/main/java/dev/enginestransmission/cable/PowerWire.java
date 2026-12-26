package dev.enginestransmission.cable;

import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.WireType.Builder;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.registry.ETItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A thick bare wire for great currents. */
public final class PowerWire {
    public static final double MOST_AMPS = 1500.0;
    /** A wire warms by its current in every tick, but by no more than this. For other wires the most is 1000 A, which this one stands for ever. */
    public static final double WARMING_AMPS = 8000.0;
    private static final DeferredRegister<WireType> WIRE_TYPES = DeferredRegister.create(CEERegistries.WIRE_TYPE, EnginesTransmission.ID);
    public static final DeferredHolder<WireType, WireType> TYPE = WIRE_TYPES.register(
        "power_wire",
        () -> new Builder(PartialModel.of(EnginesTransmission.rl("block/power_wire_segment")))
            .resistance(() -> 0.001)
            .maxTemperature(() -> (MOST_AMPS - 33.33) * 30.0)
            .droppedItem(ETItems.POWER_WIRE::get)
            .spoolItem(ETItems.POWER_WIRE_SPOOL::get)
            .thickness(0.125F)
            .build()
    );

    private PowerWire() {
    }

    public static boolean is(WireType type) {
        return type == TYPE.get();
    }

    public static void register(IEventBus bus) {
        WIRE_TYPES.register(bus);
    }
}
