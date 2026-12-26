package dev.enginestransmission.electric;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import dev.enginestransmission.engine.BigControlCasingBlock;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.engine.EngineBlockEntity;
import dev.enginestransmission.lock.LockDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class StarterDevice extends SimpleElectricalDevice {
    public static final double W_VOLTS_PER_RPM = 0.1;
    private double starterR = 1.0E7;

    public StarterDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Nullable
    private EngineBlockEntity engine() {
        if (!this.level.isLoaded(this.pos)) {
            return null;
        } else {
            BlockState state = this.level.getBlockState(this.pos);
            if (state.getBlock() instanceof BigControlCasingBlock) {
                return BigControlCasingBlock.isStarter(state) ? EngineBlock.controllerAt(this.level, this.pos) : null;
            } else if (state.getBlock() instanceof EngineBlock eb && !eb.type.big && state.getValue(EngineBlock.CELL) == 0) {
                return this.level.getBlockEntity(this.pos) instanceof EngineBlockEntity e ? e.controller() : null;
            } else {
                return null;
            }
        }
    }

    @Override
    public void preTick(BridgeCollector collector) {
        EngineBlockEntity e = this.engine();
        if (e != null) {
            this.starterR = e.starterResistance();
            Builder b = collector.builder(this.pos);
            b.resistor(0, 1, this.starterR);
            b.resistor(2, 1, e.smallLoadResistance(30.0));
            b.resistor(3, 1, e.smallLoadResistance(20.0));
            EngineBlockEntity f = e.front();
            if (f != null) {
                if (f.mounts.hasButton() || f.mounts.hasLock()) {
                    b.resistor(0, 2, LockDevice.contact(f.mounts.start()));
                }

                if (f.mounts.hasLock()) {
                    b.resistor(0, 3, LockDevice.contact(f.mounts.ignition()));
                }
            }

            b.voltageSourceWithResistance(4, 1, 1000.0, Math.abs(e.getSpeed()) * 0.1);
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        EngineBlockEntity e = this.engine();
        if (e != null) {
            double main = results.getVoltageAt(this.pos, 0, 1);
            e.onStarterPower(main, main / this.starterR, results.getVoltageAt(this.pos, 2, 1), results.getVoltageAt(this.pos, 3, 1));
        }
    }
}
