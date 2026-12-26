package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.Node;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public class TrolleyDevice extends SimpleElectricalDevice {
    private final double[] ohms = new double[]{1.0, 1.0};
    /** What each pole was joined to when this tick's currents were solved; by the time they are read the pole has moved on. */
    private final Node[] fedFrom = new Node[2];
    private final InWorldNode[] fedTo = new InWorldNode[2];

    public TrolleyDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    private TrolleyBaseBlockEntity base() {
        return this.level.isLoaded(this.pos) && this.level.getBlockEntity(this.pos) instanceof TrolleyBaseBlockEntity be ? be : null;
    }

    private InWorldNode terminal(TrolleyBaseBlockEntity be, int pole) {
        return new InWorldNode(be.isPlus(pole) ? 0 : 1, this.pos);
    }

    @Override
    public void preTick(BridgeCollector collector) {
        Arrays.fill(this.fedFrom, null);
        TrolleyBaseBlockEntity be = this.base();
        if (be != null) {
            for (TrolleyPole p : be.poles) {
                if (p.node() != null) {
                    this.fedFrom[p.index] = p.node();
                    this.fedTo[p.index] = this.terminal(be, p.index);
                    collector.builder(this.pos).resistor(this.fedTo[p.index], this.fedFrom[p.index], this.ohms[p.index] = p.ohms());
                }
            }
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        TrolleyBaseBlockEntity be = this.base();
        if (be != null) {
            double[] amps = new double[2];

            for (TrolleyPole p : be.poles) {
                if (p.node() != null && this.fedFrom[p.index] != null) {
                    amps[p.index] = results.getVoltageAt(this.fedFrom[p.index], this.fedTo[p.index]) / this.ohms[p.index];
                }

                p.measureWire(results, (ServerLevel)this.level);
            }

            be.measured(be.bothOn() ? results.getVoltageAt(this.pos, 0, 1) : 0.0, amps[0], amps[1]);
        }
    }
}
