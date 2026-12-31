package dev.enginestransmission.registry;

import dev.enginestransmission.power.StatorCoilBlock;
import dev.enginestransmission.power.TiltedShaftBlock;
import dev.enginestransmission.power.GeneratorBlock;
import dev.enginestransmission.power.ReducerBlock;
import dev.enginestransmission.power.PowerShaftBlock;
import dev.enginestransmission.battery.BigAccumulatorBlock;
import dev.enginestransmission.battery.SmallAccumulatorBlock;
import dev.enginestransmission.battery.TallAccumulatorBaseBlock;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.door.TrolleyDoorBlock;
import dev.enginestransmission.engine.BigCasingBlock;
import dev.enginestransmission.engine.BigControlCasingBlock;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.engine.EngineType;
import dev.enginestransmission.lock.IgnitionLockBlock;
import dev.enginestransmission.magnet.MagnetizerBlock;
import dev.enginestransmission.meter.MultiPoleMeterBlock;
import dev.enginestransmission.seat.DriverSeatBlock;
import dev.enginestransmission.trolley.CrossingBlock;
import dev.enginestransmission.trolley.CurveBlock;
import dev.enginestransmission.trolley.LinePartBlock;
import dev.enginestransmission.trolley.SupportBlock;
import dev.enginestransmission.trolley.SwitchBlock;
import dev.enginestransmission.trolley.TrolleyBaseBlock;
import dev.enginestransmission.wire.WireClipBlock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;

public final class ETBlocks {
    public static final Blocks BLOCKS = DeferredRegister.createBlocks("create_engines_transmission");
    public static final Map<EngineType, DeferredBlock<EngineBlock>> ENGINES = new EnumMap<>(EngineType.class);
    public static final DeferredBlock<DeskBlock> DESK = BLOCKS.register(
        "desk", () -> new DeskBlock(Properties.of().mapColor(MapColor.PODZOL).strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion())
    );
    public static final DeferredBlock<IgnitionLockBlock> IGNITION_LOCK = BLOCKS.register(
        "ignition_lock",
        () -> new IgnitionLockBlock(
            Properties.of().mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.METAL).noOcclusion().forceSolidOn().pushReaction(PushReaction.BLOCK)
        )
    );
    public static final DeferredBlock<DriverSeatBlock> DRIVER_SEAT = BLOCKS.register(
        "driver_seat",
        () -> new DriverSeatBlock(
            Properties.of()
                .mapColor(s -> s.getValue(DriverSeatBlock.COLOR).getMapColor())
                .strength(1.0F, 6.0F)
                .sound(SoundType.WOOL)
                .noOcclusion()
                .forceSolidOn()
        )
    );
    public static final DeferredBlock<TrolleyBaseBlock> TROLLEY_BASE = BLOCKS.register(
        "trolley_base", () -> new TrolleyBaseBlock(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion())
    );
    public static final DeferredBlock<TrolleyDoorBlock> TROLLEY_DOOR = BLOCKS.register(
        "trolley_door",
        () -> new TrolleyDoorBlock(
            Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.0F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .isValidSpawn((s, l, p, tx) -> false)
                .pushReaction(PushReaction.DESTROY)
        )
    );
    public static final DeferredBlock<WireClipBlock> WIRE_CLIP = BLOCKS.register(
        "wire_clip",
        () -> new WireClipBlock(
            Properties.of()
                .mapColor(MapColor.NONE)
                .instabreak()
                .sound(SoundType.METAL)
                .noOcclusion()
                .noCollission()
                .dynamicShape()
                .noLootTable()
                .pushReaction(PushReaction.DESTROY)
        )
    );
    public static final DeferredBlock<CrossingBlock> LINE_CROSSING = BLOCKS.register("line_crossing", () -> new CrossingBlock(overhead()));
    public static final DeferredBlock<SupportBlock> LINE_SUPPORT = BLOCKS.register("line_support", () -> new SupportBlock(overhead()));
    /** By how far they bend, degrees. */
    public static final Map<Integer, DeferredBlock<CurveBlock>> LINE_CURVES = new LinkedHashMap<>();
    public static final DeferredBlock<LinePartBlock> LINE_PART = BLOCKS.register("line_part", () -> new LinePartBlock(overhead().noLootTable()));
    public static final Map<Integer, DeferredBlock<SwitchBlock>> LINE_SWITCHES = new LinkedHashMap<>();
    public static final int[] ACCUMULATOR_VOLTS;
    public static final List<DeferredBlock<BigAccumulatorBlock>> ACCUMULATORS;
    public static final Map<Integer, DeferredBlock<MultiPoleMeterBlock>> METERS;
    public static final DeferredBlock<SmallAccumulatorBlock> SMALL_ACCUMULATOR;
    public static final DeferredBlock<TallAccumulatorBaseBlock> TALL_ACCUMULATOR_BASE;
    public static final DeferredBlock<PowerShaftBlock> POWER_SHAFT = BLOCKS.register(
        "power_shaft",
        () -> new PowerShaftBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion().forceSolidOn())
    );
    public static final DeferredBlock<StatorCoilBlock> STATOR_COIL = BLOCKS.register(
        "stator_coil",
        () -> new StatorCoilBlock(
            Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2.0F, 6.0F).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK)
        )
    );
    public static final DeferredBlock<ReducerBlock> REDUCER = BLOCKS.register(
        "rotation_reducer", () -> new ReducerBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion())
    );
    public static final DeferredBlock<GeneratorBlock> GENERATOR = BLOCKS.register(
        "generator", () -> new GeneratorBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion())
    );
    public static final DeferredBlock<TiltedShaftBlock> TILTED_SHAFT = BLOCKS.register(
        "tilted_shaft", () -> new TiltedShaftBlock(Properties.of().mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion())
    );
    public static final DeferredBlock<MagnetizerBlock> MAGNETIZER = BLOCKS.register(
        "impulse_magnetizer", () -> new MagnetizerBlock(Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion())
    );
    public static final DeferredBlock<Block> CHARGED_IRON_GOLD_BLOCK = BLOCKS.registerSimpleBlock(
        "charged_iron_gold_block", Properties.of().mapColor(MapColor.GOLD).strength(5.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
    );
    public static final DeferredBlock<Block> CHARGED_NETHERITE_DIAMOND_BLOCK = BLOCKS.registerSimpleBlock(
        "charged_netherite_diamond_block",
        Properties.of().mapColor(MapColor.COLOR_CYAN).strength(25.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops()
    );
    public static final DeferredBlock<BigCasingBlock> BIG_CASING;
    public static final DeferredBlock<BigControlCasingBlock> BIG_CONTROL_CASING;

    public static Block[] fittings() {
        return Stream.of(Stream.of(LINE_CROSSING, LINE_SUPPORT), LINE_CURVES.values().stream(), LINE_SWITCHES.values().stream())
            .flatMap(s -> s)
            .map(b -> b.get())
            .toArray(Block[]::new);
    }

    private static Properties overhead() {
        return Properties.of()
            .mapColor(MapColor.METAL)
            .strength(1.0F, 6.0F)
            .sound(SoundType.METAL)
            .noOcclusion()
            .noCollission()
            .forceSolidOn()
            .pushReaction(PushReaction.BLOCK);
    }

    private static Properties accumulatorProps() {
        return Properties.of()
            .mapColor(MapColor.COLOR_BLACK)
            .strength(1.5F, 6.0F)
            .sound(SoundType.NETHERITE_BLOCK)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK);
    }

    private static Properties casingProps() {
        return Properties.of()
            .mapColor(MapColor.COLOR_GRAY)
            .strength(3.5F, 6.0F)
            .sound(SoundType.NETHERITE_BLOCK)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .noLootTable()
            .dynamicShape()
            .forceSolidOn()
            .isViewBlocking((s, l, p) -> false)
            .isSuffocating((s, l, p) -> false);
    }

    private ETBlocks() {
    }

    public static void register(IEventBus bus) {
        // Up to 0.4.0 there was a panel for breakers; Electroenergetics has one.
        BLOCKS.addAlias(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "breaker_panel"),
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("electroenergetics", "electrical_panel")
        );
        BLOCKS.register(bus);
    }

    static {
        for (int bend : new int[]{30, 60, 90}) {
            LINE_CURVES.put(bend, BLOCKS.register(bend == 90 ? "line_curve" : "line_curve_" + bend, () -> new CurveBlock(overhead(), bend)));
        }

        for (int kmh : new int[]{20, 40, 60, 80}) {
            LINE_SWITCHES.put(kmh, BLOCKS.register(kmh == 20 ? "line_switch" : "line_switch_" + kmh, () -> new SwitchBlock(overhead(), kmh)));
        }

        ACCUMULATOR_VOLTS = new int[]{48, 96, 192, 384, 768, 1536};
        ACCUMULATORS = new ArrayList<>();
        METERS = new LinkedHashMap<>();

        for (int n = 4; n <= 6; n++) {
            int poles = n;
            METERS.put(
                n,
                BLOCKS.register(
                    "energy_meter_" + n + "p",
                    () -> new MultiPoleMeterBlock(Properties.of().mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion(), poles)
                )
            );
        }

        SMALL_ACCUMULATOR = BLOCKS.register("small_accumulator", () -> new SmallAccumulatorBlock(accumulatorProps()));
        TALL_ACCUMULATOR_BASE = BLOCKS.register("tall_accumulator_base", () -> new TallAccumulatorBaseBlock(accumulatorProps()));

        for (boolean tall : new boolean[]{false, true}) {
            for (int v : ACCUMULATOR_VOLTS) {
                ACCUMULATORS.add(
                    BLOCKS.register((tall ? "tall_accumulator_" : "accumulator_") + v + "v", () -> new BigAccumulatorBlock(accumulatorProps(), v, tall))
                );
            }
        }

        for (EngineType t : EngineType.values()) {
            ENGINES.put(
                t,
                BLOCKS.register(
                    t.id + "_engine",
                    () -> new EngineBlock(
                        t,
                        Properties.of()
                            .mapColor(MapColor.COLOR_GRAY)
                            .strength(3.5F, 6.0F)
                            .sound(SoundType.NETHERITE_BLOCK)
                            .noOcclusion()
                            .pushReaction(PushReaction.BLOCK)
                    )
                )
            );
        }

        BIG_CASING = BLOCKS.register("big_engine_casing", () -> new BigCasingBlock(casingProps()));
        BIG_CONTROL_CASING = BLOCKS.register("big_engine_control_casing", () -> new BigControlCasingBlock(casingProps()));
    }
}
