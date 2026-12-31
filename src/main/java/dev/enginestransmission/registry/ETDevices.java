package dev.enginestransmission.registry;

import dev.enginestransmission.power.PowerSourceDevice;
import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import dev.enginestransmission.battery.BigAccumulatorDevice;
import dev.enginestransmission.desk.DeskDevice;
import dev.enginestransmission.door.DoorDevice;
import dev.enginestransmission.electric.StarterDevice;
import dev.enginestransmission.lock.LockDevice;
import dev.enginestransmission.magnet.MagnetizerDevice;
import dev.enginestransmission.meter.MultiPoleMeterDevice;
import dev.enginestransmission.trolley.FittingDevice;
import dev.enginestransmission.trolley.TrolleyDevice;
import dev.enginestransmission.wire.WireClipDevice;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ETDevices {
    public static final DeferredRegister<SimulatedDeviceType<?>> DEVICES = DeferredRegister.create(
        CEERegistries.SIMULATED_DEVICE_TYPE, "create_engines_transmission"
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<StarterDevice>> STARTER = DEVICES.register(
        "engine_starter",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "engine_starter"),
            (type, level, pos, sd) -> new StarterDevice(level, pos, sd, type),
            Stream.<Block>concat(ETBlocks.ENGINES.values().stream().map(b -> b.get()), Stream.of(ETBlocks.BIG_CONTROL_CASING.get())).toList()
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<DeskDevice>> DESK = DEVICES.register(
        "engine_desk",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "engine_desk"),
            (type, level, pos, sd) -> new DeskDevice(level, pos, sd, type),
            List.of(ETBlocks.DESK.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<LockDevice>> IGNITION_LOCK = DEVICES.register(
        "ignition_lock",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "ignition_lock"),
            (type, level, pos, sd) -> new LockDevice(level, pos, sd, type),
            List.of(ETBlocks.IGNITION_LOCK.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<BigAccumulatorDevice>> ACCUMULATOR = DEVICES.register(
        "accumulator",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "accumulator"),
            (type, level, pos, sd) -> new BigAccumulatorDevice(level, pos, sd, type),
            Stream.<Block>concat(ETBlocks.ACCUMULATORS.stream().map(b -> b.get()), Stream.of(ETBlocks.SMALL_ACCUMULATOR.get())).toList()
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<TrolleyDevice>> TROLLEY = DEVICES.register(
        "trolley_base",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "trolley_base"),
            (type, level, pos, sd) -> new TrolleyDevice(level, pos, sd, type),
            List.of(ETBlocks.TROLLEY_BASE.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<FittingDevice>> LINE_FITTING = DEVICES.register(
        "line_fitting",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "line_fitting"),
            (type, level, pos, sd) -> new FittingDevice(level, pos, sd, type),
            Stream.concat(Stream.of(ETBlocks.fittings()), Stream.of(ETBlocks.LINE_PART.get())).toList()
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<WireClipDevice>> WIRE_CLIP = DEVICES.register(
        "wire_clip",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "wire_clip"),
            (type, level, pos, sd) -> new WireClipDevice(level, pos, sd, type),
            List.of(ETBlocks.WIRE_CLIP.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<DoorDevice>> TROLLEY_DOOR = DEVICES.register(
        "trolley_door",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "trolley_door"),
            (type, level, pos, sd) -> new DoorDevice(level, pos, sd, type),
            List.of(ETBlocks.TROLLEY_DOOR.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<PowerSourceDevice>> POWER_SOURCE = DEVICES.register(
        "generator",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "generator"),
            (type, level, pos, sd) -> new PowerSourceDevice(level, pos, sd, type),
            List.of(ETBlocks.GENERATOR.get())
        )
    );
    public static final DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<MagnetizerDevice>> MAGNETIZER = DEVICES.register(
        "impulse_magnetizer",
        () -> new SimulatedDeviceType<>(
            ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "impulse_magnetizer"),
            (type, level, pos, sd) -> new MagnetizerDevice(level, pos, sd, type),
            List.of(ETBlocks.MAGNETIZER.get())
        )
    );
    public static final Map<Integer, DeferredHolder<SimulatedDeviceType<?>, SimulatedDeviceType<MultiPoleMeterDevice>>> METERS = new LinkedHashMap<>();

    private ETDevices() {
    }

    public static void register(IEventBus bus) {
        DEVICES.register(bus);
    }

    static {
        for (int n = 4; n <= 6; n++) {
            int poles = n;
            String id = "energy_meter_" + n + "p";
            METERS.put(
                n,
                DEVICES.register(
                    id,
                    () -> new SimulatedDeviceType<>(
                        ResourceLocation.fromNamespaceAndPath("create_engines_transmission", id),
                        (type, level, pos, sd) -> new MultiPoleMeterDevice(level, pos, sd, type, poles),
                        List.of(ETBlocks.METERS.get(poles).get())
                    )
                )
            );
        }
    }
}
