package dev.enginestransmission.magnet;

import com.george_vi.electroenergetics.content.transmission_distribution.hv_capacitor.HVCapacitorDevice;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The coil of the magnetizer. It takes nothing until the impulse, and that is far shorter than a tick, so it is not left to the simulation:
 * the energy, C * V * V / 2, is taken right out of the high voltage capacitors that its two studs are wired to.
 */
public class MagnetizerDevice extends SimpleElectricalDevice {
    private static final int MOST_NODES = 512;
    private Set<HVCapacitorDevice> bank = Set.of();
    private int wait;
    private double volts;
    private double stored;
    private double asked;
    private double paid;

    public MagnetizerDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    int capacitors() {
        return this.bank.size();
    }

    double volts() {
        return this.volts;
    }

    /** Joules. */
    double stored() {
        return this.stored;
    }

    /** Fires as soon as this tick of the simulation is over. */
    void ask(double joules) {
        this.asked = joules;
    }

    /** What the last impulse gave, only once. */
    double takePaid() {
        double p = this.paid;
        this.paid = 0.0;
        return p;
    }

    @Override
    public void postTick(SimulationResults results) {
        if (--this.wait <= 0) {
            this.wait = 10;
            this.bank = this.find();
        }

        this.measure();
        if (this.asked > 0.0 && this.stored >= this.asked) {
            double left = Math.sqrt(1.0 - this.asked / this.stored);

            for (HVCapacitorDevice c : this.bank) {
                if (c.isValid() && c.properties != null) {
                    // Both, because the capacitor copies the one into the other either before this or after.
                    c.properties.lastVoltage *= left;
                    c.lastVoltage = c.properties.lastVoltage;
                }
            }

            this.paid = this.asked;
            this.measure();
        }

        this.asked = 0.0;
    }

    private void measure() {
        this.volts = 0.0;
        this.stored = 0.0;

        for (HVCapacitorDevice c : this.bank) {
            if (c.isValid() && c.properties != null && Double.isFinite(c.properties.lastVoltage)) {
                double v = Math.abs(c.properties.lastVoltage);
                this.volts = Math.max(this.volts, v);
                this.stored += c.capacitance * v * v / 2.0;
            }
        }
    }

    /** All capacitors that have one contact on the wires of the one stud and the other contact on those of the other. */
    private Set<HVCapacitorDevice> find() {
        InfrastructureSavedData sd = InfrastructureSavedData.load((ServerLevel)this.level);
        Set<InWorldNode> one = this.wires(sd, 0);
        Set<InWorldNode> two = this.wires(sd, 1);
        Set<HVCapacitorDevice> out = new LinkedHashSet<>();
        if (one.contains(new InWorldNode(1, this.pos))) {
            return out;
        }

        for (InWorldNode n : one) {
            if ((n.id() == 0 || n.id() == 1) && two.contains(new InWorldNode(1 - n.id(), n.sourcePos()))) {
                HVCapacitorDevice c = this.capacitor(n.sourcePos());
                if (c != null) {
                    out.add(c);
                }
            }
        }

        return out;
    }

    /** The capacitor that has its contacts at this place: itself, or through a double connector on top of it. */
    private HVCapacitorDevice capacitor(BlockPos at) {
        HVCapacitorDevice c = this.deviceSD.getDevice(at, HVCapacitorDevice.class);
        if (c != null) {
            return c;
        }

        for (Direction d : Direction.values()) {
            c = this.deviceSD.getDevice(at.relative(d.getOpposite()), HVCapacitorDevice.class);
            if (c != null && c.facing == d) {
                return c;
            }
        }

        return null;
    }

    private Set<InWorldNode> wires(InfrastructureSavedData sd, int stud) {
        InWorldNode start = new InWorldNode(stud, this.pos);
        Set<InWorldNode> seen = new HashSet<>();
        Deque<InWorldNode> next = new ArrayDeque<>();
        seen.add(start);
        next.add(start);

        while (!next.isEmpty() && seen.size() < MOST_NODES) {
            InWorldNode n = next.poll();

            for (InWorldNodeConnection c : sd.getConnections(n)) {
                WireData w = sd.getConnectionData(c);
                InWorldNode other = c.node1().equals(n) ? c.node2() : c.node1();
                if (w != null && !w.wireType().isDecorative() && seen.add(other)) {
                    next.add(other);
                }
            }
        }

        return seen;
    }
}
