package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleNonTickingElectricalDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Only holds the places on a wheel mount that something is hooked onto. */
public class CableEyeDevice extends SimpleNonTickingElectricalDevice {
    public CableEyeDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }
}
