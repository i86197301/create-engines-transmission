package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorDevice;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class BigAccumulatorDevice extends AccumulatorDevice {
    public BigAccumulatorDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
        this.properties1 = new ScaledAccumulatorProperties();
        this.properties2 = new ScaledAccumulatorProperties();
    }

    private void readBlock() {
        if (this.level.isLoaded(this.pos)) {
            BlockState s = this.level.getBlockState(this.pos);
            if (s.getBlock() instanceof BigAccumulatorBlock || s.getBlock() instanceof SmallAccumulatorBlock) {
                if (this.level.getBlockEntity(this.pos) instanceof BigAccumulatorBlockEntity be) {
                    this.isDoubleCell = s.getValue(AccumulatorBlock.STACK).isDouble();
                    int var7 = be.size();
                    ScaledAccumulatorProperties[] ps = new ScaledAccumulatorProperties[]{
                        (ScaledAccumulatorProperties)this.properties1, (ScaledAccumulatorProperties)this.properties2
                    };

                    for (int i = 0; i < 2; i++) {
                        int v = be.cellVolts(i + 1);
                        ps[i].cellVoltage = v;
                        ps[i].capacity = Accumulators.capacity(v, var7);
                        ps[i].internalResistance = Accumulators.resistance(var7);
                    }
                }
            }
        }
    }

    @Override
    public void update() {
        super.update();
        this.readBlock();
    }

    @Override
    public void preTick(BridgeCollector bridges) {
        this.readBlock();
        super.preTick(bridges);
    }
}
