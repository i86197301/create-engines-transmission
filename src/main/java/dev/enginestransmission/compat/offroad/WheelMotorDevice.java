package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.TickingElectricalDevice;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The motor of a wheel mount as a part of the circuit: a load between its two contacts. */
public class WheelMotorDevice extends CableEyeDevice implements TickingElectricalDevice {
    private double ohms;

    public WheelMotorDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Nullable
    private WheelMotor motor() {
        return this.level.isLoaded(this.pos) && this.level.getBlockEntity(this.pos) instanceof MotorMount mount ? mount.motor() : null;
    }

    @Override
    public void preTick(BridgeCollector bridges) {
        WheelMotor motor = this.motor();
        if (motor != null) {
            this.ohms = motor.ohms();
            bridges.builder(this.pos).resistor(0, 1, this.ohms);
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        WheelMotor motor = this.motor();
        if (motor != null) {
            double[] one = results.getVoltages(new InWorldNode(0, this.pos));
            double[] two = results.getVoltages(new InWorldNode(1, this.pos));

            for (int i = 0; i < Math.min(one.length, two.length); i++) {
                motor.power(one[i] - two[i], this.ohms);
            }
        }
    }
}
