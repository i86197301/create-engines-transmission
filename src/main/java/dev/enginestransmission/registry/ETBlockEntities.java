package dev.enginestransmission.registry;

import dev.enginestransmission.power.GeneratorBlockEntity;
import dev.enginestransmission.power.ReducerBlockEntity;
import dev.enginestransmission.power.StatorCoilBlockEntity;
import dev.enginestransmission.power.PowerShaftBlockEntity;
import dev.enginestransmission.battery.BigAccumulatorBlockEntity;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.door.TrolleyDoorBlockEntity;
import dev.enginestransmission.engine.BigCasingBlockEntity;
import dev.enginestransmission.engine.EngineBlockEntity;
import dev.enginestransmission.lock.IgnitionLockBlockEntity;
import dev.enginestransmission.magnet.MagnetizerBlockEntity;
import dev.enginestransmission.meter.MultiPoleMeterBlockEntity;
import dev.enginestransmission.seat.DriverSeatBlockEntity;
import dev.enginestransmission.trolley.FittingBlockEntity;
import dev.enginestransmission.trolley.LinePartBlockEntity;
import dev.enginestransmission.trolley.TrolleyBaseBlockEntity;
import dev.enginestransmission.wire.WireClipBlockEntity;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ETBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "create_engines_transmission");
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineBlockEntity>> ENGINE = TYPES.register("engine", () -> {
        Block[] blocks = ETBlocks.ENGINES.values().stream().map(b -> b.get()).toArray(Block[]::new);
        return Builder.of((pos, state) -> new EngineBlockEntity(ETBlockEntities.ENGINE.get(), pos, state), blocks).build(null);
    });
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeskBlockEntity>> DESK = TYPES.register(
        "desk", () -> Builder.of((pos, state) -> new DeskBlockEntity(ETBlockEntities.DESK.get(), pos, state), ETBlocks.DESK.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IgnitionLockBlockEntity>> IGNITION_LOCK = TYPES.register(
        "ignition_lock",
        () -> Builder.of((pos, state) -> new IgnitionLockBlockEntity(ETBlockEntities.IGNITION_LOCK.get(), pos, state), ETBlocks.IGNITION_LOCK.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DriverSeatBlockEntity>> DRIVER_SEAT = TYPES.register(
        "driver_seat",
        () -> Builder.of((pos, state) -> new DriverSeatBlockEntity(ETBlockEntities.DRIVER_SEAT.get(), pos, state), ETBlocks.DRIVER_SEAT.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrolleyBaseBlockEntity>> TROLLEY_BASE = TYPES.register(
        "trolley_base", () -> Builder.of((pos, state) -> new TrolleyBaseBlockEntity(ETBlockEntities.TROLLEY_BASE.get(), pos, state), ETBlocks.TROLLEY_BASE.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrolleyDoorBlockEntity>> TROLLEY_DOOR = TYPES.register(
        "trolley_door", () -> Builder.of((pos, state) -> new TrolleyDoorBlockEntity(ETBlockEntities.TROLLEY_DOOR.get(), pos, state), ETBlocks.TROLLEY_DOOR.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WireClipBlockEntity>> WIRE_CLIP = TYPES.register(
        "wire_clip", () -> Builder.of((pos, state) -> new WireClipBlockEntity(ETBlockEntities.WIRE_CLIP.get(), pos, state), ETBlocks.WIRE_CLIP.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FittingBlockEntity>> LINE_FITTING = TYPES.register(
        "line_fitting", () -> Builder.of((pos, state) -> new FittingBlockEntity(ETBlockEntities.LINE_FITTING.get(), pos, state), ETBlocks.fittings()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LinePartBlockEntity>> LINE_PART = TYPES.register(
        "line_part", () -> Builder.of((pos, state) -> new LinePartBlockEntity(ETBlockEntities.LINE_PART.get(), pos, state), ETBlocks.LINE_PART.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BigAccumulatorBlockEntity>> ACCUMULATOR = TYPES.register(
        "accumulator",
        () -> Builder.of(
                (pos, state) -> new BigAccumulatorBlockEntity(ETBlockEntities.ACCUMULATOR.get(), pos, state),
                Stream.concat(ETBlocks.ACCUMULATORS.stream().map(b -> b.get()), Stream.of(ETBlocks.SMALL_ACCUMULATOR.get())).toArray(Block[]::new)
            )
            .build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiPoleMeterBlockEntity>> METER = TYPES.register(
        "energy_meter",
        () -> Builder.of(
                (pos, state) -> new MultiPoleMeterBlockEntity(ETBlockEntities.METER.get(), pos, state),
                ETBlocks.METERS.values().stream().map(b -> b.get()).toArray(Block[]::new)
            )
            .build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerShaftBlockEntity>> POWER_SHAFT = TYPES.register(
        "power_shaft",
        () -> Builder.of((pos, state) -> new PowerShaftBlockEntity(ETBlockEntities.POWER_SHAFT.get(), pos, state), ETBlocks.POWER_SHAFT.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReducerBlockEntity>> REDUCER = TYPES.register(
        "rotation_reducer",
        () -> Builder.of((pos, state) -> new ReducerBlockEntity(ETBlockEntities.REDUCER.get(), pos, state), ETBlocks.REDUCER.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR = TYPES.register(
        "generator",
        () -> Builder.of((pos, state) -> new GeneratorBlockEntity(ETBlockEntities.GENERATOR.get(), pos, state), ETBlocks.GENERATOR.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MagnetizerBlockEntity>> MAGNETIZER = TYPES.register(
        "impulse_magnetizer",
        () -> Builder.of((pos, state) -> new MagnetizerBlockEntity(ETBlockEntities.MAGNETIZER.get(), pos, state), ETBlocks.MAGNETIZER.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StatorCoilBlockEntity>> STATOR_COIL = TYPES.register(
        "stator_coil", () -> Builder.of(StatorCoilBlockEntity::new, ETBlocks.STATOR_COIL.get()).build(null)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BigCasingBlockEntity>> BIG_CASING = TYPES.register(
        "big_engine_casing",
        () -> Builder.of((pos, state) -> new BigCasingBlockEntity(ETBlockEntities.BIG_CASING.get(), pos, state), ETBlocks.BIG_CASING.get(), ETBlocks.BIG_CONTROL_CASING.get())
            .build(null)
    );

    private ETBlockEntities() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(ETBlockEntities::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(FluidHandler.BLOCK, ENGINE.get(), EngineBlockEntity::fluidHandler);
        event.registerBlockEntity(FluidHandler.BLOCK, BIG_CASING.get(), BigCasingBlockEntity::fluidHandler);
    }
}
