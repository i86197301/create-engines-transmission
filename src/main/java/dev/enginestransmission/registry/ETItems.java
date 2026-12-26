package dev.enginestransmission.registry;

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
    public static final DeferredItem<Item> START_BUTTON = ITEMS.register(
        "start_button", () -> new HintItem(new Properties(), "create_engines_transmission.engine.button_hint")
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
    public static final DeferredItem<GraphiteInsertItem> GRAPHITE_INSERT;
    public static final DeferredItem<TrolleyRopeItem> TROLLEY_ROPE;
    public static final List<DeferredItem<BigAccumulatorItem>> ACCUMULATORS;
    public static final DeferredItem<BlockItem> BREAKER_PANEL;
    public static final List<DeferredItem<MultiPoleMeterItem>> METERS;
    public static final List<DeferredItem<SmallAccumulatorItem>> SMALL_ACCUMULATORS;

    private ETItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    static {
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
        BREAKER_PANEL = ITEMS.registerSimpleBlockItem("breaker_panel", ETBlocks.BREAKER_PANEL);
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
            } else if (!i.isSwitch()) {
                String name = switch (i) {
                    case THROTTLE -> "throttle_lever";
                    case TACHOMETER -> "tachometer";
                    case AMMETER -> "ammeter";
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
