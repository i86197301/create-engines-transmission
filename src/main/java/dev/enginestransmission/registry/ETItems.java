package dev.enginestransmission.registry;

import com.simibubi.create.content.processing.AssemblyOperatorBlockItem;
import dev.enginestransmission.EnginesTransmission;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import dev.enginestransmission.battery.BigAccumulatorBlock;
import dev.enginestransmission.battery.BigAccumulatorItem;
import dev.enginestransmission.battery.SmallAccumulatorItem;
import dev.enginestransmission.cable.PowerWireSpoolItem;
import dev.enginestransmission.cable.ThrottleCableSpoolItem;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.InstrumentItem;
import dev.enginestransmission.desk.ReverserItem;
import dev.enginestransmission.door.TrolleyDoorItem;
import dev.enginestransmission.engine.EngineItem;
import dev.enginestransmission.engine.EngineType;
import dev.enginestransmission.guide.GuideItem;
import dev.enginestransmission.lock.HintItem;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.meter.MultiPoleMeterBlock;
import dev.enginestransmission.meter.MultiPoleMeterItem;
import dev.enginestransmission.seat.DriverSeatItem;
import dev.enginestransmission.trolley.CurveBlock;
import dev.enginestransmission.trolley.FittingItem;
import dev.enginestransmission.trolley.GraphiteInsertItem;
import dev.enginestransmission.trolley.PoleSectionItem;
import dev.enginestransmission.trolley.SupportItem;
import dev.enginestransmission.trolley.SwitchBlock;
import dev.enginestransmission.trolley.TrolleyRopeItem;
import dev.enginestransmission.wire.CarryingCableItem;
import dev.enginestransmission.wire.WireTensionerItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class ETItems {
    public static final Items ITEMS = DeferredRegister.createItems("create_engines_transmission");
    public static final Map<EngineType, DeferredItem<EngineItem>> ENGINES = new EnumMap<>(EngineType.class);
    public static final DeferredItem<BlockItem> DESK = ITEMS.registerSimpleBlockItem("desk", ETBlocks.DESK);
    public static final Map<DeskBlock.Instrument, DeferredItem<? extends Item>> INSTRUMENTS = new EnumMap<>(DeskBlock.Instrument.class);
    public static final DeferredItem<LockItem> IGNITION_LOCK = ITEMS.register(
        "ignition_lock", () -> new LockItem(ETBlocks.IGNITION_LOCK.get(), new Properties())
    );
    public static final DeferredItem<Item> KEY = ITEMS.register(
        "ignition_key", () -> new HintItem(new Properties(), "create_engines_transmission.lock.key_hint")
    );
    public static final DeferredItem<Item> REVERSER_KEY = ITEMS.register(
        "reverser_key", () -> new HintItem(new Properties(), "create_engines_transmission.desk.reverser.key_hint")
    );
    public static final DeferredItem<Item> THROTTLE_CABLE = ITEMS.registerSimpleItem("throttle_cable");
    public static final DeferredItem<ThrottleCableSpoolItem> THROTTLE_CABLE_SPOOL = ITEMS.register(
        "throttle_cable_spool", () -> new ThrottleCableSpoolItem(new Properties())
    );
    public static final DeferredItem<Item> POWER_WIRE = ITEMS.registerSimpleItem("power_wire");
    public static final DeferredItem<PowerWireSpoolItem> POWER_WIRE_SPOOL = ITEMS.register(
        "power_wire_spool", () -> new PowerWireSpoolItem(new Properties())
    );
    public static final DeferredItem<WireTensionerItem> WIRE_TENSIONER = ITEMS.register(
        "wire_tensioner", () -> new WireTensionerItem(new Properties())
    );
    public static final DeferredItem<CarryingCableItem> CARRYING_CABLE = ITEMS.register(
        "carrying_cable", () -> new CarryingCableItem(new Properties())
    );
    public static final DeferredItem<BlockItem> DRIVER_SEAT = ITEMS.register(
        "driver_seat", () -> new DriverSeatItem(ETBlocks.DRIVER_SEAT.get(), new Properties())
    );
    public static final DeferredItem<DoubleHighBlockItem> TROLLEY_DOOR = ITEMS.register(
        "trolley_door", () -> new TrolleyDoorItem(ETBlocks.TROLLEY_DOOR.get(), new Properties())
    );
    public static final DeferredItem<BlockItem> TROLLEY_BASE = ITEMS.registerSimpleBlockItem("trolley_base", ETBlocks.TROLLEY_BASE);
    public static final DeferredItem<BlockItem> LINE_CROSSING = ITEMS.register(
        "line_crossing", () -> new FittingItem(ETBlocks.LINE_CROSSING.get(), new Properties())
    );
    public static final DeferredItem<BlockItem> LINE_SUPPORT = ITEMS.register(
        "line_support", () -> new SupportItem(ETBlocks.LINE_SUPPORT.get(), new Properties())
    );
    public static final List<DeferredItem<BlockItem>> LINE_CURVES = new ArrayList<>();
    public static final List<DeferredItem<BlockItem>> LINE_SWITCHES = new ArrayList<>();
    /** Sections that add 1, 2 and 3 blocks to a pole. */
    public static final List<DeferredItem<PoleSectionItem>> POLE_SECTIONS = new ArrayList<>();
    public static final DeferredItem<GuideItem> GUIDE = ITEMS.register("guide_book", () -> new GuideItem(new Properties().stacksTo(1)));
    /** Mk. I, II and III. */
    public static final List<DeferredItem<Item>> TURBINES = new ArrayList<>();
    public static final List<DeferredItem<Item>> MAGNETS = new ArrayList<>();
    /** What can be wound around a stator, one by one. */
    public static final TagKey<Item> STATOR_WIRES = TagKey.create(Registries.ITEM, EnginesTransmission.rl("stator_wires"));
    public static final DeferredItem<BlockItem> REDUCER = ITEMS.registerSimpleBlockItem("rotation_reducer", ETBlocks.REDUCER);
    public static final DeferredItem<BlockItem> GENERATOR = ITEMS.registerSimpleBlockItem("generator", ETBlocks.GENERATOR);
    public static final DeferredItem<BlockItem> TILTED_SHAFT = ITEMS.registerSimpleBlockItem("tilted_shaft", ETBlocks.TILTED_SHAFT);
    /** Clicked on a depot or a belt it goes two blocks above, as the machines of Create do. */
    public static final DeferredItem<BlockItem> MAGNETIZER = ITEMS.register(
        "impulse_magnetizer", () -> new AssemblyOperatorBlockItem(ETBlocks.MAGNETIZER.get(), new Properties())
    );
    /** Alloys for magnets: as they come from the mixer, magnetized, and nine of those in a block. */
    public static final DeferredItem<Item> IRON_GOLD_INGOT = ITEMS.register(
        "iron_gold_ingot", () -> new HintItem(new Properties(), "create_engines_transmission.alloy.hint1")
    );
    public static final DeferredItem<Item> CHARGED_IRON_GOLD_INGOT = ITEMS.registerSimpleItem("charged_iron_gold_ingot");
    public static final DeferredItem<BlockItem> CHARGED_IRON_GOLD_BLOCK = ITEMS.registerSimpleBlockItem(ETBlocks.CHARGED_IRON_GOLD_BLOCK);
    public static final DeferredItem<Item> NETHERITE_DIAMOND_INGOT = ITEMS.register(
        "netherite_diamond_ingot", () -> new HintItem(new Properties().fireResistant(), "create_engines_transmission.alloy.hint2")
    );
    public static final DeferredItem<Item> CHARGED_NETHERITE_DIAMOND_INGOT = ITEMS.registerSimpleItem(
        "charged_netherite_diamond_ingot", new Properties().fireResistant()
    );
    public static final DeferredItem<BlockItem> CHARGED_NETHERITE_DIAMOND_BLOCK = ITEMS.registerSimpleBlockItem(
        ETBlocks.CHARGED_NETHERITE_DIAMOND_BLOCK, new Properties().fireResistant()
    );
    public static final DeferredItem<GraphiteInsertItem> GRAPHITE_INSERT;
    public static final DeferredItem<TrolleyRopeItem> TROLLEY_ROPE;
    public static final List<DeferredItem<BigAccumulatorItem>> ACCUMULATORS;
    public static final List<DeferredItem<MultiPoleMeterItem>> METERS;
    public static final List<DeferredItem<SmallAccumulatorItem>> SMALL_ACCUMULATORS;

    private ETItems() {
    }

    /** What was made of this item of ours is that item now. */
    private static void become(String ours, String mod, String name) {
        ITEMS.addAlias(EnginesTransmission.rl(ours), ResourceLocation.fromNamespaceAndPath(mod, name));
    }

    public static void register(IEventBus bus) {
        // The first builds of 0.4.0 had a shaft of their own and a terminal instead of the brushes.
        become("power_shaft", "create", "shaft");
        become("stator_terminal", "electroenergetics", "alternator_brushes");
        // Instruments of our own that gave way to those of other mods.
        become("ammeter", "electroenergetics", "ammeter");
        become("door_button", "electroenergetics", "momentary_switch");
        become("breaker_panel", "electroenergetics", "electrical_panel");
        become("start_button", "minecraft", "stone_button");
        if (EnginesTransmission.AERONAUTICS) {
            become("speedometer", "simulated", "velocity_sensor");
            become("motor_controller", "simulated", "throttle_lever");
        } else {
            become("motor_controller", "create", "analog_lever");
        }

        ITEMS.register(bus);
    }

    static {
        for (int mk = 1; mk <= 3; mk++) {
            int n = mk;
            TURBINES.add(ITEMS.register("turbine_mk" + n, () -> new HintItem(new Properties(), "create_engines_transmission.turbine.hint" + n)));
            MAGNETS.add(ITEMS.register("magnet_mk" + n, () -> new HintItem(new Properties(), "create_engines_transmission.magnet.hint" + n)));
        }

        for (DeferredBlock<CurveBlock> b : ETBlocks.LINE_CURVES.values()) {
            LINE_CURVES.add(ITEMS.register(b.getId().getPath(), () -> new FittingItem(b.get(), new Properties())));
        }

        for (DeferredBlock<SwitchBlock> b : ETBlocks.LINE_SWITCHES.values()) {
            LINE_SWITCHES.add(ITEMS.register(b.getId().getPath(), () -> new FittingItem(b.get(), new Properties())));
        }

        for (int n = 1; n <= PoleSectionItem.LONGEST; n++) {
            int blocks = n;
            POLE_SECTIONS.add(ITEMS.register("pole_section" + (n == 1 ? "" : "_" + n), () -> new PoleSectionItem(blocks, new Properties())));
        }

        GRAPHITE_INSERT = ITEMS.register("graphite_insert", () -> new GraphiteInsertItem(new Properties()));
        TROLLEY_ROPE = ITEMS.register("trolley_rope", () -> new TrolleyRopeItem(new Properties()));
        ACCUMULATORS = new ArrayList<>();
        METERS = new ArrayList<>();

        for (DeferredBlock<MultiPoleMeterBlock> b : ETBlocks.METERS.values()) {
            METERS.add(ITEMS.register(b.getId().getPath(), () -> new MultiPoleMeterItem(b.get(), new Properties().stacksTo(1))));
        }

        SMALL_ACCUMULATORS = new ArrayList<>();

        for (int v : ETBlocks.ACCUMULATOR_VOLTS) {
            SMALL_ACCUMULATORS.add(
                ITEMS.register("small_accumulator_" + v + "v", () -> new SmallAccumulatorItem(ETBlocks.SMALL_ACCUMULATOR.get(), v, new Properties()))
            );
        }

        for (DeferredBlock<BigAccumulatorBlock> b : ETBlocks.ACCUMULATORS) {
            ACCUMULATORS.add(ITEMS.register(b.getId().getPath(), () -> new BigAccumulatorItem(b.get(), new Properties())));
        }

        for (DeskBlock.Instrument i : DeskBlock.Instrument.values()) {
            if (i == DeskBlock.Instrument.LOCK) {
                INSTRUMENTS.put(i, IGNITION_LOCK);
            } else if (!i.isSwitch() && !i.borrowed()) {
                String name = switch (i) {
                    case THROTTLE -> "throttle_lever";
                    case TACHOMETER -> "tachometer";
                    default -> i.id();
                };
                INSTRUMENTS.put(
                    i,
                    ITEMS.register(
                        name, () -> i == DeskBlock.Instrument.REVERSER ? new ReverserItem(new Properties()) : new InstrumentItem(i, new Properties())
                    )
                );
            }
        }

        for (EngineType t : EngineType.values()) {
            ENGINES.put(t, ITEMS.register(t.id + "_engine", () -> new EngineItem(ETBlocks.ENGINES.get(t).get(), new Properties().stacksTo(1))));
        }
    }
}
