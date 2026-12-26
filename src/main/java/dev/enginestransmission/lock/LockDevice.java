package dev.enginestransmission.lock;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class LockDevice extends SimpleElectricalDevice {
    public static final double CLOSED = 0.001;
    public static final double OPEN = 1.0E7;

    public LockDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    public static double contact(boolean closed) {
        return closed ? 0.001 : 1.0E7;
    }

    @Override
    public void preTick(BridgeCollector collector) {
        if (this.level.isLoaded(this.pos) && this.level.getBlockEntity(this.pos) instanceof IgnitionLockBlockEntity be) {
            Builder b = collector.builder(this.pos);
            b.resistor(0, 1, contact(be.lock.acc()));
            b.resistor(0, 2, contact(be.lock.ignition()));
            b.resistor(0, 3, contact(be.lock.start()));
        }
    }
}
