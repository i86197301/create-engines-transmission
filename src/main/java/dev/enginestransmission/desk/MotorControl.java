package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.config.CEEConfigs;
import com.george_vi.electroenergetics.content.transmission_distribution.transformer.TransformerElectricalProperties;
import com.george_vi.electroenergetics.foundation.nodes.DirectionalNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.WrappedIndexedNode;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import com.george_vi.electroenergetics.simulation.electrical_properties.ElectricalProperties;
import dev.enginestransmission.compat.ControlledMotor;
import dev.ryanhcode.sable.companion.SableCompanion;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

public final class MotorControl {
    private static final double SENSE = 1000000.0;
    private static final double THROUGH = 5.0;
    private static final int MOST_NODES = 1024;
    private static final double CONTACT = 0.001;
    /** Nodes inside the controller, away from the numbers of the desk's contacts. */
    private static final int CHOPPER_IN = 10000;
    private static final int CHOPPER_OUT = 10001;
    /** How long a pedal has to be missing before the lever drives by itself, ticks: a row is not whole at once when it loads. */
    private static final int PEDAL_GONE = 40;
    private final DeskBlockEntity desk;
    private int lever;
    private double volts;
    private int motors;
    private List<BlockPos> found = List.of();
    /** The part of the supply's voltage given to the motor, 0 to 1. */
    private float given;
    private boolean driving;
    private boolean withPedal;
    private int missing;
    private boolean swapped;
    private double sentVolts;
    private int sentMotors;

    MotorControl(DeskBlockEntity desk) {
        this.desk = desk;
    }

    public int lever() {
        return this.lever;
    }

    public void setLever(int t) {
        t = Math.clamp(t, 0, 100);
        if (t != this.lever) {
            this.lever = t;
            this.desk.setChanged();
            this.desk.sendData();
        }
    }

    public double volts() {
        return this.volts;
    }

    public int motors() {
        return this.motors;
    }

    /** The lever sets the voltage. A gas pedal on the row only lets it through to the motor, and without it pressed nothing goes there. */
    public float demand() {
        if (this.desk.rowBrake() > 0.0F || this.desk.rowParked()) {
            return 0.0F;
        }

        return this.withPedal ? this.lever * this.desk.rowGas() / 100.0F : this.lever;
    }

    int way() {
        if (!this.desk.has(DeskBlock.Instrument.MOTOR_CONTROLLER) || this.demand() < 1.0F) {
            return 0;
        }

        Reverser r = this.desk.reverserInUse();
        return r == null ? 1 : r.way();
    }

    void preTick(Builder b) {
        b.resistor(DeskBlock.Contact.SUPPLY_PLUS.id, DeskBlock.Contact.SUPPLY_MINUS.id, 1000000.0);
        int way = this.way();
        this.given = way == 0 ? 0.0F : Math.min(1.0F, this.demand() / 100.0F);
        if (way != 0) {
            boolean straight = way > 0 != this.swapped;
            int plus = (straight ? DeskBlock.Contact.MOTOR_1 : DeskBlock.Contact.MOTOR_2).id;
            b.resistor(DeskBlock.Contact.SUPPLY_MINUS.id, (straight ? DeskBlock.Contact.MOTOR_2 : DeskBlock.Contact.MOTOR_1).id, CONTACT);
            if (this.given > 0.995F) {
                b.resistor(DeskBlock.Contact.SUPPLY_PLUS.id, plus, CONTACT);
            } else {
                this.chop(b, plus);
            }
        }
    }

    /** Gives the motor a part of the voltage without losing the rest: the supply is loaded that many times less than the motor. */
    private void chop(Builder b, int motor) {
        BlockPos pos = this.desk.getBlockPos();
        InWorldNode plus = new InWorldNode(DeskBlock.Contact.SUPPLY_PLUS.id, pos);
        InWorldNode minus = new InWorldNode(DeskBlock.Contact.SUPPLY_MINUS.id, pos);
        InWorldNode to = new InWorldNode(motor, pos);
        InWorldNode in = new InWorldNode(CHOPPER_IN, pos);
        InWorldNode out = new InWorldNode(CHOPPER_OUT, pos);
        TransformerElectricalProperties ep = new TransformerElectricalProperties(
            1.0 / this.given, new DirectionalNodeConnection(minus, in), new DirectionalNodeConnection(out, to)
        );
        b.collector.bridge(plus, in, ElectricalProperties.resistor(CONTACT));
        b.collector.bridge(out, minus, ElectricalProperties.resistor(CONTACT));
        b.collector.bridge(in, minus, ep);
        b.collector.bridge(out, to, ep.getOtherProperties());
    }

    void postTick(SimulationResults results, Level level, BlockPos pos) {
        double[] plus = results.getVoltages(new InWorldNode(DeskBlock.Contact.SUPPLY_PLUS.id, pos));
        double[] minus = results.getVoltages(new InWorldNode(DeskBlock.Contact.SUPPLY_MINUS.id, pos));
        this.volts = 0.0;
        double most = 0.0;

        for (int i = 0; i < Math.min(plus.length, minus.length); i++) {
            this.volts += (plus[i] - minus[i]) / plus.length;
            most = Math.max(most, Math.abs(plus[i] - minus[i]));
        }

        if (Math.abs(this.volts) > 5.0) {
            this.swapped = this.volts < 0.0;
        }

        boolean drives = this.given > 0.0F;
        boolean stop = !drives && this.driving;
        if (!stop && (level.getGameTime() % (drives ? 5 : 20) == 0L || drives && !this.driving)) {
            this.found = motorsOn(results, level, pos);
        }

        this.driving = drives;
        this.motors = this.found.size();
        if (drives || stop) {
            Direction ahead = VehicleWheels.ahead(this.desk);
            Direction to = this.way() < 0 ? ahead.getOpposite() : ahead;
            Object vehicle = SableCompanion.INSTANCE.getContaining(level, pos);

            for (BlockPos at : this.found) {
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof ControlledMotor motor) {
                    boolean here = Objects.equals(vehicle, SableCompanion.INSTANCE.getContaining(level, at));
                    motor.engines_transmission$run(this.given, most, here ? to : null);
                }
            }
        }
    }

    private static List<BlockPos> motorsOn(SimulationResults results, Level level, BlockPos pos) {
        Set<InWorldNode> one = reached(results, DeskBlock.Contact.MOTOR_1, pos);
        Set<InWorldNode> two = reached(results, DeskBlock.Contact.MOTOR_2, pos);
        boolean both = one.size() > 1 && two.size() > 1;
        Set<BlockPos> out = new LinkedHashSet<>();

        for (Set<InWorldNode> side : List.of(one, two)) {
            for (InWorldNode n : side) {
                BlockPos at = n.sourcePos();
                if (n.id() <= 1
                    && level.isLoaded(at)
                    && level.getBlockEntity(at) instanceof ControlledMotor
                    && (!both || (side == one ? two : one).contains(new InWorldNode(1 - n.id(), at)))) {
                    out.add(at);
                }
            }
        }

        return List.copyOf(out);
    }

    private static Set<InWorldNode> reached(SimulationResults results, DeskBlock.Contact from, BlockPos desk) {
        Set<InWorldNode> out = new HashSet<>();
        WrappedIndexedNode start = results.circuitBuilder.getNode(new InWorldNode(from.id, desk));
        if (start == null) {
            return out;
        }

        Deque<WrappedIndexedNode> todo = new ArrayDeque<>(List.of(start));
        out.add(new InWorldNode(from.id, desk));
        Set<Integer> seen = new HashSet<>(Set.of(start.ordinal));

        while (!todo.isEmpty() && seen.size() < 1024) {
            for (Entry<ElectricalProperties> e : todo.poll().adjacency.int2ObjectEntrySet()) {
                if (e.getValue().isSimpleResistor()
                    && !(e.getValue().resistance() > 5.0)
                    && seen.add(e.getIntKey())) {
                    WrappedIndexedNode n = results.circuitBuilder.getNode(e.getIntKey());
                    if (n.node instanceof InWorldNode w) {
                        if (w.sourcePos().equals(desk) && w.id() >= DeskBlock.Contact.SUPPLY_PLUS.id && w.id() <= DeskBlock.Contact.MOTOR_2.id) {
                            continue;
                        }

                        out.add(w);
                    }

                    todo.add(n);
                }
            }
        }

        return out;
    }

    void tick(long time) {
        if (this.desk.rowWith(DeskBlock.Instrument.GAS_PEDAL) != null) {
            this.missing = 0;
            if (!this.withPedal) {
                this.withPedal = true;
                this.desk.setChanged();
                this.desk.sendData();
            }
        } else if (this.withPedal && ++this.missing > PEDAL_GONE) {
            // The lever must not start the motors just because the pedal is taken away.
            this.withPedal = false;
            this.lever = 0;
            this.desk.setChanged();
            this.desk.sendData();
        }

        if (time % 10L == 0L && (this.motors != this.sentMotors || !(Math.abs(this.volts - this.sentVolts) < Math.max(1.0, Math.abs(this.volts) * 0.02)))) {
            this.sentMotors = this.motors;
            this.sentVolts = this.volts;
            this.desk.sendData();
        }
    }

    private static int least() {
        return CEEConfigs.server().voltageValues.motorMinVoltage.get();
    }

    /** The state in a few words. The lever has its own place on the desk's screen, so there it is left out. */
    public Component describe(boolean lever) {
        String p = "create_engines_transmission.desk.motor.";
        long v = Math.round(Math.abs(this.volts));
        if (v < 1L) {
            return Component.translatable(p + "no_supply");
        } else if (this.motors == 0) {
            return Component.translatable(p + "no_motor");
        } else {
            return v < least()
                ? Component.translatable(p + "low", v, least())
                : Component.translatable(p + (lever ? "runs_lever" : "runs"), Math.round(Math.abs(this.volts) * this.part()), v, this.lever);
        }
    }

    /** The part of the supply's voltage that goes to the motor now, 0 to 1. */
    public float part() {
        return this.way() == 0 ? 0.0F : this.demand() / 100.0F;
    }

    public boolean ready() {
        return this.motors > 0 && Math.round(Math.abs(this.volts)) >= least();
    }

    void clear() {
        this.lever = this.motors = 0;
        this.withPedal = false;
        this.volts = 0.0;
        this.found = List.of();
    }

    void write(CompoundTag tag, boolean clientPacket) {
        tag.putInt("Controller", this.lever);
        tag.putBoolean("SupplySwapped", this.swapped);
        tag.putBoolean("WithPedal", this.withPedal);
        if (clientPacket) {
            tag.putFloat("Volts", (float)this.volts);
            tag.putInt("Motors", this.motors);
        }
    }

    void read(CompoundTag tag, boolean clientPacket) {
        this.lever = tag.getInt("Controller");
        this.swapped = tag.getBoolean("SupplySwapped");
        this.withPedal = tag.getBoolean("WithPedal");
        if (clientPacket) {
            this.volts = tag.getFloat("Volts");
            this.motors = tag.getInt("Motors");
        }
    }
}
