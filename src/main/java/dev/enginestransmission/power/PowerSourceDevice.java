package dev.enginestransmission.power;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.base.GeneratingDevice;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Contact 0 is plus, contact 1 is minus. */
public class PowerSourceDevice extends GeneratingDevice {
    private double power;
    private double voltage = 48.0;
    private double volts;
    private double amps;

    public PowerSourceDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Nullable
    static PowerSourceDevice at(Level level, BlockPos pos) {
        return level instanceof ServerLevel sl ? DevicesSavedData.load(sl).getDevice(pos, PowerSourceDevice.class) : null;
    }

    void set(double power, double voltage) {
        this.power = power;
        this.voltage = voltage;
    }

    double volts() {
        return this.volts;
    }

    double amps() {
        return this.amps;
    }

    @Override
    public void preTick(BridgeCollector bridges) {
        if (this.storedEnergy <= 0.0) {
            bridges.builder(this.pos).resistor(0, 1, 1.0E6);
        } else {
            super.preTick(bridges);
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        this.volts = results.getVoltageAt(this.pos, 0, 1);
        this.amps = Math.abs(results.getCurrentThrough(this.pos, 0, 1));
        super.postTick(results);
    }

    @Override
    protected double getVoltage() {
        return this.voltage;
    }

    @Override
    protected double getPower() {
        return this.power;
    }

    @Override
    public void read(CompoundTag tag) {
        this.power = tag.getDouble("Power");
        this.voltage = tag.contains("Voltage") ? tag.getDouble("Voltage") : 48.0;
        this.storedEnergy = tag.getDouble("StoredEnergy");
    }

    @Override
    public void write(CompoundTag tag) {
        tag.putDouble("Power", this.power);
        tag.putDouble("Voltage", this.voltage);
        tag.putDouble("StoredEnergy", this.storedEnergy);
    }
}
