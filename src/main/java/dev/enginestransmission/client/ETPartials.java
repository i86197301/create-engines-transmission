package dev.enginestransmission.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.desk.DeskBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public final class ETPartials {
    public static final Map<DeskBlock.Instrument, PartialModel> DESK = new EnumMap<>(
        Map.ofEntries(
            Map.entry(DeskBlock.Instrument.LOCK, desk("lock")),
            Map.entry(DeskBlock.Instrument.THROTTLE, desk("throttle_slot")),
            Map.entry(DeskBlock.Instrument.TACHOMETER, desk("tacho")),
            Map.entry(DeskBlock.Instrument.AMMETER, desk("ammeter")),
            Map.entry(DeskBlock.Instrument.SPEEDOMETER, desk("speedometer")),
            Map.entry(DeskBlock.Instrument.PARKING_BRAKE, desk("parking_brake")),
            Map.entry(DeskBlock.Instrument.STEERING_WHEEL, desk("wheel_base")),
            Map.entry(DeskBlock.Instrument.GAS_PEDAL, desk("pedal_base")),
            Map.entry(DeskBlock.Instrument.BRAKE_PEDAL, desk("pedal_base")),
            Map.entry(DeskBlock.Instrument.SWITCH, desk("switch")),
            Map.entry(DeskBlock.Instrument.DOUBLE_SWITCH, desk("double_switch")),
            Map.entry(DeskBlock.Instrument.ROUTE_SELECTOR, desk("selector_base")),
            Map.entry(DeskBlock.Instrument.MOTOR_CONTROLLER, desk("controller")),
            Map.entry(DeskBlock.Instrument.REVERSER, desk("reverser")),
            Map.entry(DeskBlock.Instrument.DOOR_BUTTON, desk("door_button")),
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
            Map.entry(DeskBlock.Instrument.MOTOR_CONTROLLER, desk("controller_lever")),
            Map.entry(DeskBlock.Instrument.REVERSER, desk("reverser_key")),
            Map.entry(DeskBlock.Instrument.DOOR_BUTTON, desk("door_button_cap"))
        )
    );
    public static final PartialModel STUD_BASE = desk("stud_base");
    public static final PartialModel STUD_PIN = desk("stud_pin");
    public static final PartialModel CABLE_EYE = desk("cable_eye");
    public static final PartialModel BRAKE_LAMP = desk("brake_lamp");
    public static final PartialModel PANEL_TIE = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/breaker_panel/tie")
    );
    public static final PartialModel PANEL_BUS_STRAP = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/breaker_panel/bus_strap")
    );
    public static final PartialModel BUTTON = PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/mount/button"));
    public static final PartialModel BUTTON_CAP = PartialModel.of(
        ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/mount/button_cap")
    );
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
    public static final PartialModel WIRE_CLIP = PartialModel.of(EnginesTransmission.rl("block/wire_clip/clip"));
    public static final PartialModel DOOR_PLUS = PartialModel.of(EnginesTransmission.rl("block/trolley_door/contact_plus"));
    public static final PartialModel DOOR_MINUS = PartialModel.of(EnginesTransmission.rl("block/trolley_door/contact_minus"));
    public static final PartialModel SEAT_CONSOLE = PartialModel.of(EnginesTransmission.rl("block/vehicle/seat_console"));
    public static final PartialModel WIRE_CORNER = PartialModel.of(EnginesTransmission.rl("block/wire_clip/corner"));

    private ETPartials() {
    }

    private static PartialModel trolley(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/trolley/" + name));
    }

    private static PartialModel desk(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("create_engines_transmission", "block/desk/" + name));
    }

    public static void init() {
    }
}
