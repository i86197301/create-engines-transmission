package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleNonTickingElectricalDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class WireClipDevice extends SimpleNonTickingElectricalDevice {
    public WireClipDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }
}
