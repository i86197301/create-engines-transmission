package dev.enginestransmission.door;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The door's drive: a load between its two contacts that takes the same power at any voltage. */
public class DoorDevice extends SimpleElectricalDevice {
    private static final double POWER = 20.0;
    private static final double IDLE = 1000.0;
    private double ohms = IDLE;

    public DoorDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    /** The contacts are on the upper half, the door's block entity is on the lower one. */
    @Nullable
    private TrolleyDoorBlockEntity door() {
        return this.level.isLoaded(this.pos)
                && TrolleyDoorBlock.hasContacts(this.level.getBlockState(this.pos))
                && this.level.getBlockEntity(this.pos.below()) instanceof TrolleyDoorBlockEntity be
            ? be
            : null;
    }

    @Override
    public void preTick(BridgeCollector collector) {
        if (this.door() != null) {
            collector.builder(this.pos).resistor(TrolleyDoorBlock.PLUS, TrolleyDoorBlock.MINUS, this.ohms);
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        TrolleyDoorBlockEntity be = this.door();
        if (be != null) {
            double v = Math.abs(results.getVoltageAt(this.pos, TrolleyDoorBlock.PLUS, TrolleyDoorBlock.MINUS));
            double wanted = v >= TrolleyDoorBlockEntity.HOLDS_TO ? Math.clamp(v * v / POWER, 10.0, 1.0E7) : IDLE;
            this.ohms += (wanted - this.ohms) * 0.5;
            be.measured(v);
        }
    }
}
