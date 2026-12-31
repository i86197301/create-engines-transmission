package dev.enginestransmission.client;

import java.util.List;
import java.util.stream.IntStream;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.desk.DeskBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class ETPartials {
    public static final Map<DeskBlock.Instrument, PartialModel> DESK = new EnumMap<>(
        Map.ofEntries(
            Map.entry(DeskBlock.Instrument.LOCK, desk("lock")),
            Map.entry(DeskBlock.Instrument.THROTTLE, desk("throttle_slot")),
            Map.entry(DeskBlock.Instrument.TACHOMETER, desk("tacho")),
            Map.entry(DeskBlock.Instrument.AMMETER, gauge("ammeter")),
            Map.entry(DeskBlock.Instrument.VOLTMETER, gauge("voltmeter")),
            Map.entry(DeskBlock.Instrument.SPEEDOMETER, gauge("velocity_sensor")),
            Map.entry(DeskBlock.Instrument.PARKING_BRAKE, desk("parking_brake")),
            Map.entry(DeskBlock.Instrument.STEERING_WHEEL, desk("wheel_base")),
            Map.entry(DeskBlock.Instrument.GAS_PEDAL, desk("pedal_base")),
            Map.entry(DeskBlock.Instrument.BRAKE_PEDAL, desk("pedal_base")),
            Map.entry(DeskBlock.Instrument.SWITCH, desk("switch")),
            Map.entry(DeskBlock.Instrument.DOUBLE_SWITCH, desk("double_switch")),
            Map.entry(DeskBlock.Instrument.ROUTE_SELECTOR, desk("selector_base")),
            Map.entry(DeskBlock.Instrument.MOTOR_CONTROLLER, lever("block")),
            Map.entry(DeskBlock.Instrument.REVERSER, desk("reverser")),
            Map.entry(DeskBlock.Instrument.MOMENTARY_SWITCH, desk("momentary_switch")),
            Map.entry(DeskBlock.Instrument.EMERGENCY_STOP, desk("emergency_stop"))
        )
    );
    public static final PartialModel KEY = desk("key");
    public static final Map<DeskBlock.Instrument, PartialModel> DESK_MOVING = new EnumMap<>(
        Map.ofEntries(
            Map.entry(DeskBlock.Instrument.LOCK, KEY),
            Map.entry(DeskBlock.Instrument.THROTTLE, desk("throttle_lever")),
            Map.entry(DeskBlock.Instrument.STEERING_WHEEL, desk("wheel")),
            Map.entry(DeskBlock.Instrument.PARKING_BRAKE, desk("parking_brake_lever")),
            Map.entry(DeskBlock.Instrument.GAS_PEDAL, desk("gas_pedal")),
            Map.entry(DeskBlock.Instrument.BRAKE_PEDAL, desk("brake_pedal")),
            Map.entry(DeskBlock.Instrument.SWITCH, desk("switch_lever")),
            Map.entry(DeskBlock.Instrument.DOUBLE_SWITCH, desk("double_switch_lever")),
            Map.entry(DeskBlock.Instrument.MOMENTARY_SWITCH, desk("momentary_button")),
            Map.entry(DeskBlock.Instrument.EMERGENCY_STOP, desk("emergency_stop_head")),
            Map.entry(DeskBlock.Instrument.ROUTE_SELECTOR, desk("selector_knob")),
            Map.entry(DeskBlock.Instrument.MOTOR_CONTROLLER, lever("handle")),
            Map.entry(DeskBlock.Instrument.REVERSER, desk("reverser_key"))
        )
    );
    public static final PartialModel STUD_BASE = desk("stud_base");
    public static final PartialModel STUD_PIN = desk("stud_pin");
    public static final PartialModel CABLE_EYE = desk("cable_eye");
    /** The needle of the gauges of Electroenergetics. */
    public static final PartialModel DIAL = gauge("dial");
    /** The lamp on the lever for the motors, tinted by how far it is pulled. */
    public static final PartialModel LEVER_LAMP = lever(EnginesTransmission.AERONAUTICS ? "diode" : "indicator");
    @Nullable
    public static final PartialModel LEVER_BUTTON = EnginesTransmission.AERONAUTICS ? lever("button") : null;
    /** The middle of a desk's panel, that lets one see inside: alone, joined on the left, on the right, on both sides. */
    public static final List<PartialModel> DESK_COVERS = List.of(desk("cover"), desk("cover_left"), desk("cover_right"), desk("cover_middle"));
    /** The niche below it, in the same order: it has a side wall only where the desk does not go on. */
    public static final List<PartialModel> DESK_INSIDES = List.of(desk("inside"), desk("inside_left"), desk("inside_right"), desk("inside_middle"));
    /** Where the steering cable hooks onto a wheel mount: hardly to be seen. */
    public static final PartialModel CABLE_SOCKET = PartialModel.of(EnginesTransmission.rl("block/vehicle/cable_socket"));
    public static final PartialModel BRAKE_LAMP = desk("brake_lamp");
    public static final PartialModel ENGINE_LOCK = PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/mount/lock"));
    public static final PartialModel TROLLEY_SWIVEL = trolley("swivel");
    public static final PartialModel TROLLEY_HOLDER = trolley("holder");
    public static final PartialModel TROLLEY_TUBE = trolley("tube");
    public static final PartialModel TROLLEY_COLLAR = trolley("collar");
    public static final PartialModel TROLLEY_COUPLING = trolley("coupling");
    public static final PartialModel TROLLEY_SPRING = trolley("spring");
    public static final PartialModel TROLLEY_DAMPER = trolley("damper");
    public static final PartialModel TROLLEY_RING = trolley("ring");
    public static final PartialModel TROLLEY_HEAD = trolley("head");
    public static final PartialModel TROLLEY_INSERT = trolley("insert");
    public static final PartialModel TROLLEY_ROPE = trolley("rope");
    public static final PartialModel LINE_TONGUE = PartialModel.of(EnginesTransmission.rl("block/overhead/tongue"));
    public static final PartialModel LINE_ARROW = PartialModel.of(EnginesTransmission.rl("block/overhead/arrow"));
    public static final PartialModel LINE_TENSIONER = PartialModel.of(EnginesTransmission.rl("block/overhead/tensioner"));
    public static final PartialModel LINE_CABLE_CLAMP = PartialModel.of(EnginesTransmission.rl("block/overhead/cable_clamp"));
    public static final PartialModel LINE_CABLE = PartialModel.of(EnginesTransmission.rl("block/overhead/cable"));
    public static final PartialModel LINE_DROPPER = PartialModel.of(EnginesTransmission.rl("block/overhead/dropper"));
    public static final PartialModel LINE_SADDLE = PartialModel.of(EnginesTransmission.rl("block/overhead/saddle"));
    public static final PartialModel LINE_ARM = PartialModel.of(EnginesTransmission.rl("block/overhead/arm"));
    public static final PartialModel LINE_ARM_END = PartialModel.of(EnginesTransmission.rl("block/overhead/arm_end"));
    public static final PartialModel LINE_FLANGE = PartialModel.of(EnginesTransmission.rl("block/overhead/flange"));
    public static final PartialModel DOOR_LEFT = PartialModel.of(EnginesTransmission.rl("block/trolley_door/fold_left"));
    public static final PartialModel DOOR_RIGHT = PartialModel.of(EnginesTransmission.rl("block/trolley_door/fold_right"));
    public static final PartialModel DOOR_PLUS = PartialModel.of(EnginesTransmission.rl("block/trolley_door/contact_plus"));
    public static final PartialModel DOOR_MINUS = PartialModel.of(EnginesTransmission.rl("block/trolley_door/contact_minus"));
    public static final PartialModel SEAT_CONSOLE = PartialModel.of(EnginesTransmission.rl("block/vehicle/seat_console"));

    public static final PartialModel POWER_SHAFT = PartialModel.of(EnginesTransmission.rl("block/power/shaft"));
    public static final PartialModel POWER_SHAFT_HALF = PartialModel.of(EnginesTransmission.rl("block/power/shaft_half"));
    /** By their grade, then by how many there are. */
    public static final List<List<PartialModel>> ROTOR_MAGNETS = List.of(rotors(1), rotors(2), rotors(3));
    public static final List<PartialModel> TURBINES = List.of(marks("turbine_mk", 1), marks("turbine_mk", 2), marks("turbine_mk", 3));
    public static final List<PartialModel> TURBINE_BLADES = List.of(marks("turbine_blades_mk", 1), marks("turbine_blades_mk", 2), marks("turbine_blades_mk", 3));
    public static final PartialModel TURBINE_FOOT = PartialModel.of(EnginesTransmission.rl("block/power/turbine_skirt"));

    private static List<PartialModel> rotors(int mk) {
        return IntStream.rangeClosed(1, 8).mapToObj(n -> marks("rotor_mk" + mk + "_", n)).toList();
    }

    private static PartialModel marks(String name, int mk) {
        return PartialModel.of(EnginesTransmission.rl("block/power/" + name + mk));
    }

    private ETPartials() {
    }

    private static PartialModel trolley(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/trolley/" + name));
    }

    private static PartialModel desk(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/desk/" + name));
    }

    /** Drawn as the mod it comes from draws it in its electrical panel. */
    private static PartialModel gauge(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("electroenergetics", "block/electrical_panel/attachments/" + name));
    }

    private static PartialModel lever(String name) {
        return PartialModel.of(
            EnginesTransmission.AERONAUTICS
                ? ResourceLocation.fromNamespaceAndPath("simulated", "block/throttle_lever/" + name)
                : ResourceLocation.fromNamespaceAndPath("create", "block/analog_lever/" + name)
        );
    }

    public static void init() {
    }
}
