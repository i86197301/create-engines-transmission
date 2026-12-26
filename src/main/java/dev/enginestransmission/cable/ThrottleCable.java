package dev.enginestransmission.cable;

import com.george_vi.electroenergetics.CEEPartialModels;
import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.WireType.Builder;
import dev.enginestransmission.client.ClientHooks;
import dev.enginestransmission.registry.ETItems;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ThrottleCable {
    private static final DeferredRegister<WireType> WIRE_TYPES = DeferredRegister.create(CEERegistries.WIRE_TYPE, "create_engines_transmission");
    public static final DeferredHolder<WireType, WireType> TYPE = WIRE_TYPES.register(
        "throttle_cable",
        () -> new Builder(CEEPartialModels.HEAVILY_INSULATED_WIRE_SEGMENT)
            .resistance(() -> 1.0E11)
            .insulationResistance(1.0E11)
            .maxInsulationVoltage(() -> 1.0E11)
            .maxTemperature(() -> 1.0E11)
            .droppedItem(ETItems.THROTTLE_CABLE::get)
            .spoolItem(ETItems.THROTTLE_CABLE_SPOOL::get)
            .maxLength(() -> 32)
            .sag(0.7F)
            .thickness(0.1875F)
            .build()
    );
    static final ThreadLocal<Boolean> PLACING = ThreadLocal.withInitial(() -> false);

    private ThrottleCable() {
    }

    public static boolean is(WireType type) {
        return type == TYPE.get();
    }

    public static boolean holdingCable(Level level) {
        return level != null && level.isClientSide ? ClientHooks.holdingThrottleCable() : PLACING.get();
    }

    public static void register(IEventBus bus) {
        WIRE_TYPES.register(bus);
    }
}
