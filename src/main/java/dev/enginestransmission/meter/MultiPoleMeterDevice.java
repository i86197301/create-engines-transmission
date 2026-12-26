package dev.enginestransmission.meter;

import com.george_vi.electroenergetics.content.cut_off_switch.SwitchingBehaviour;
import com.george_vi.electroenergetics.content.energy_meter.TriPolarEnergyMeterDevice;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class MultiPoleMeterDevice extends TriPolarEnergyMeterDevice {
    private final int poles;
    private SwitchingBehaviour[] contacts;
    private final double[][] vin;
    private final double[][] vout;

    public MultiPoleMeterDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type, int poles) {
        super(level, pos, sd, type);
        this.poles = poles;
        this.vin = new double[poles][];
        this.vout = new double[poles][];
        this.contacts = new SwitchingBehaviour[poles];

        for (int k = 0; k < poles; k++) {
            this.contacts[k] = new SwitchingBehaviour();
        }
    }

    @Override
    public void preTick(BridgeCollector bridges) {
        Builder builder = bridges.builder(this.pos);

        for (int k = 0; k < this.poles; k++) {
            double r = this.contacts[k].resistance();
            if (r < 1.0E10) {
                builder.resistor(k, this.poles + k, r);
            }

            if (k < this.poles - 1) {
                builder.resistor(k, this.poles - 1, 1000000.0);
            }
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        int length = Integer.MAX_VALUE;

        for (int k = 0; k < this.poles; k++) {
            this.vin[k] = results.getVoltages(new InWorldNode(k, this.pos), this.vin[k]);
            this.vout[k] = results.getVoltages(new InWorldNode(this.poles + k, this.pos), this.vout[k]);
            length = Math.min(length, Math.min(this.vin[k].length, this.vout[k].length));
        }

        double power = 0.0;
        double[] amps = new double[this.poles];
        double[] volts = new double[this.poles];
        int n = this.poles - 1;

        for (int i = 0; i < length; i++) {
            for (int k = 0; k < this.poles; k++) {
                double a = (this.vin[k][i] - this.vout[k][i]) / this.contacts[k].resistance();
                double v = this.vin[k][i] - this.vin[n][i];
                amps[k] += a / length;
                volts[k] += v / length;
                if (Math.abs(a) > 0.01) {
                    double p = a * v;
                    this.totalEnergy += p / 72000.0 / (1000.0 * length);
                    power += p / length;
                }
            }
        }

        boolean loaded = this.level.isLoaded(this.pos);
        Vec3 particles = loaded ? this.pos.getCenter() : null;

        for (int k = 0; k < this.poles; k++) {
            this.contacts[k].isClosed = this.isClosed;
            this.contacts[k].postTickNoParticles(results.getVoltageAt(this.pos, k, this.poles + k), particles, this.level);
        }

        if (loaded) {
            if (this.be == null && this.level.getBlockEntity(this.pos) instanceof MultiPoleMeterBlockEntity m) {
                this.be = m;
            }

            if (this.be != null) {
                if (this.be.isRemoved()) {
                    this.be = null;
                    return;
                }

                if (this.be instanceof MultiPoleMeterBlockEntity m) {
                    m.setPoles(this.isClosed ? amps : new double[this.poles], volts);
                }

                this.be.setTotalEnergy((float)this.totalEnergy);
                this.be.activePower = this.isClosed ? power : 0.0;
            }
        }
    }

    @Override
    public void read(CompoundTag tag) {
        this.totalEnergy = tag.getDouble("TotalEnergy");
        this.isClosed = tag.getBoolean("Closed");
        ListTag list = tag.getList("Contacts", 10);

        for (int k = 0; k < this.contacts.length; k++) {
            this.contacts[k] = k < list.size() ? new SwitchingBehaviour(list.getCompound(k)) : new SwitchingBehaviour();
        }

        this.behaviour1 = this.behaviour2 = this.behaviour3 = this.contacts[0];
    }

    @Override
    public void write(CompoundTag tag) {
        tag.putDouble("TotalEnergy", this.totalEnergy);
        tag.putBoolean("Closed", this.isClosed);
        ListTag list = new ListTag();

        for (SwitchingBehaviour c : this.contacts) {
            list.add(c.write());
        }

        tag.put("Contacts", list);
    }
}
