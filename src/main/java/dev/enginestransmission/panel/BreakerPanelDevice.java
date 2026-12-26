package dev.enginestransmission.panel;

import com.george_vi.electroenergetics.CEESoundEvents;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.SendSparkPacket;
import com.george_vi.electroenergetics.foundation.SendSparkPacket.SparkSize;
import com.george_vi.electroenergetics.foundation.device.ElectricalDevice;
import com.george_vi.electroenergetics.foundation.device.SimpleElectricalDevice;
import com.george_vi.electroenergetics.simulation.BridgeCollector;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.BridgeCollector.Builder;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class BreakerPanelDevice extends SimpleElectricalDevice {
    public PanelState state = new PanelState();

    public BreakerPanelDevice(Level level, BlockPos pos, DevicesSavedData sd, SimulatedDeviceType<?> type) {
        super(level, pos, sd, type);
    }

    @Override
    public void preTick(BridgeCollector bridges) {
        Builder b = bridges.builder(this.pos);

        for (int k = 0; k < 4; k++) {
            PanelState.Module m = this.state.modules[k];
            if (m.present()) {
                double r = m.behaviour.resistance();
                if (r < 1.0E10) {
                    b.resistor(BreakerPanelBlock.in(k), BreakerPanelBlock.out(k), r);
                }

                if (m.bus > 0) {
                    b.resistor(BreakerPanelBlock.bus(m.bus), BreakerPanelBlock.in(k), 0.001);
                }
            }
        }
    }

    @Override
    public void postTick(SimulationResults results) {
        boolean loaded = this.level.isLoaded(this.pos);
        BlockState bs = loaded ? this.level.getBlockState(this.pos) : null;
        Direction facing = bs != null && bs.hasProperty(BreakerPanelBlock.FACING) ? bs.getValue(BreakerPanelBlock.FACING) : null;

        for (int k = 0; k < 4; k++) {
            PanelState.Module m = this.state.modules[k];
            if (m.present()) {
                double v = Math.abs(results.getVoltageAt(this.pos, BreakerPanelBlock.in(k), BreakerPanelBlock.out(k)));
                double i = v / m.behaviour.resistance();
                if (Math.abs(i - m.current) > Math.max(0.05, 0.02 * Math.abs(m.current))) {
                    this.state.dirty = true;
                }

                m.current = m.closed ? i : 0.0;
                m.temp = ElectricalDevice.updateTemp(m.temp, (float)i);
                if (i < 1.0 || !m.closed) {
                    m.temp = 0.0F;
                }

                Vec3 spark = facing == null ? null : BreakerPanelBlock.moduleCentre(this.pos, facing, k);
                if (m.closed && (m.temp > ElectricalDevice.finalTempAt(m.amps) || i > 5.0 * m.amps)) {
                    this.state.setGroup(k, false);
                    CEESoundEvents.playOnServer(this.level, this.pos, CEESoundEvents.MCB_TRIP.get(), 1.0F, 1.0F);
                    if (spark != null && this.level instanceof ServerLevel sl) {
                        CatnipServices.NETWORK.sendToClientsAround(sl, spark, 40.0, new SendSparkPacket(spark, SparkSize.MEDIUM));
                    }
                }

                if (i > 30.0 && !m.closed && spark != null && this.level instanceof ServerLevel sl) {
                    CatnipServices.NETWORK.sendToClientsAround(sl, spark, 40.0, new SendSparkPacket(spark, SparkSize.SMALL));
                }
            }
        }

        for (int k = 0; k < 4; k++) {
            PanelState.Module m = this.state.modules[k];
            if (m.present()) {
                double v = Math.abs(results.getVoltageAt(this.pos, BreakerPanelBlock.in(k), BreakerPanelBlock.out(k)));
                m.behaviour.isClosed = m.closed;
                if (facing == null) {
                    m.behaviour.postTickNoParticles(v, null, this.level);
                } else {
                    m.behaviour.postTick(v, BreakerPanelBlock.moduleCentre(this.pos, facing, k), this.level);
                }
            }
        }
    }

    @Override
    public void read(CompoundTag tag) {
        this.state.read(tag, this.level.registryAccess(), false);
    }

    @Override
    public void write(CompoundTag tag) {
        this.state.write(tag, this.level.registryAccess(), false);
    }
}
