package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.RMSHolder;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import dev.enginestransmission.lock.LockDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class DeskDevice extends SimpleElectricalDevice {
    private static final double SHUNT = 0.001;
    private static final double SIGNAL_LOAD = 1000000.0;
    private static final double TACHO_POWER = 5.0;
    private static final double TACHO_MIN_V = 6.0;
    private double tachoR = 100.0;
    /** The voltmeter shows the last two ticks together, as the one it is made of. */
    private final RMSHolder volts = new RMSHolder(2);

    public DeskDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Override
    public void preTick(BridgeCollector collector) {
        if (this.level.isLoaded(this.pos)) {
            if (this.level.getBlockEntity(this.pos) instanceof DeskBlockEntity be) {
                Builder var9 = collector.builder(this.pos);
                if (be.has(DeskBlock.Instrument.LOCK)) {
                    var9.resistor(DeskBlock.Contact.LOCK_30.id, DeskBlock.Contact.LOCK_ACC.id, LockDevice.contact(be.lock.acc()));
                    var9.resistor(DeskBlock.Contact.LOCK_30.id, DeskBlock.Contact.LOCK_15.id, LockDevice.contact(be.lock.ignition()));
                    var9.resistor(DeskBlock.Contact.LOCK_30.id, DeskBlock.Contact.LOCK_50.id, LockDevice.contact(be.lock.start()));
                }

                if (be.has(DeskBlock.Instrument.TACHOMETER)) {
                    var9.resistor(DeskBlock.Contact.TACHO_PLUS.id, DeskBlock.Contact.TACHO_GROUND.id, this.tachoR);
                    var9.resistor(DeskBlock.Contact.TACHO_SIGNAL.id, DeskBlock.Contact.TACHO_GROUND.id, 1000000.0);
                }

                if (be.has(DeskBlock.Instrument.MOTOR_CONTROLLER)) {
                    be.motorControl.preTick(var9);
                }

                if (be.has(DeskBlock.Instrument.AMMETER)) {
                    var9.resistor(DeskBlock.Contact.AMMETER_IN.id, DeskBlock.Contact.AMMETER_OUT.id, 0.001);
                }

                for (Placed p : be.items()) {
                    if (p.kind == DeskBlock.Instrument.VOLTMETER) {
                        var9.resistor(p.contact(0), p.contact(1), 1000000.0);
                    }

                    for (int k = 0; k < p.kind.poles; k++) {
                        double r = p.poles[k].resistance();
                        if (r < 1.0E10) {
                            var9.resistor(p.node(k, false), p.node(k, true), r);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        if (this.level.isLoaded(this.pos) && this.level.getBlockEntity(this.pos) instanceof DeskBlockEntity be) {
            if (be.has(DeskBlock.Instrument.TACHOMETER)) {
                double v = Math.abs(results.getVoltageAt(this.pos, DeskBlock.Contact.TACHO_PLUS.id, DeskBlock.Contact.TACHO_GROUND.id));
                this.tachoR = Math.max(10.0, Math.min(1.0E7, v * v / 5.0));
                be.setTacho(v >= 6.0);
            }

            if (be.has(DeskBlock.Instrument.MOTOR_CONTROLLER)) {
                be.motorControl.postTick(results, this.level, this.pos);
            }

            if (be.has(DeskBlock.Instrument.AMMETER)) {
                be.setAmps(results.getVoltageAt(this.pos, DeskBlock.Contact.AMMETER_IN.id, DeskBlock.Contact.AMMETER_OUT.id) / 0.001);
            }

            for (Placed p : be.items()) {
                if (p.kind == DeskBlock.Instrument.VOLTMETER) {
                    this.volts.add(results.getVoltageAt(this.pos, p.contact(0), p.contact(1)));
                    be.setVolts(this.volts.get());
                }

                for (int k = 0; k < p.kind.poles; k++) {
                    p.poles[k].isClosed = p.closed;
                    p.poles[k]
                        .postTick(
                            results.getVoltageAt(this.pos, p.node(k, false), p.node(k, true)),
                            DeskGeometry.toWorld(p.kind.surface, p.u, 1.0, p.v, be.getBlockState().getValue(DeskBlock.FACING), this.pos),
                            this.level
                        );
                }
            }
        }
    }
}
