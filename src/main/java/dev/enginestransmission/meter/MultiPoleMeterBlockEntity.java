package dev.enginestransmission.meter;

import com.george_vi.electroenergetics.content.energy_meter.EnergyMeterBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class MultiPoleMeterBlockEntity extends EnergyMeterBlockEntity implements IHaveGoggleInformation {
    private double[] amps = new double[0];
    private double[] volts = new double[0];

    public MultiPoleMeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    void setPoles(double[] amps, double[] volts) {
        this.amps = amps;
        this.volts = volts;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            CompoundTag p = new CompoundTag();

            for (int k = 0; k < this.amps.length; k++) {
                p.putDouble("A" + k, this.amps[k]);
                p.putDouble("V" + k, this.volts[k]);
            }

            p.putInt("N", this.amps.length);
            tag.put("Poles", p);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket && tag.contains("Poles")) {
            CompoundTag p = tag.getCompound("Poles");
            int n = p.getInt("N");
            this.amps = new double[n];
            this.volts = new double[n];

            for (int k = 0; k < n; k++) {
                this.amps[k] = p.getDouble("A" + k);
                this.volts[k] = p.getDouble("V" + k);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (this.getBlockState().getBlock() instanceof MultiPoleMeterBlock b) {
            tooltip.add(
                Component.literal("    ").append(Component.translatable("create_engines_transmission.meter.goggles", b.poles)).withStyle(ChatFormatting.WHITE)
            );
            tooltip.add(
                Component.literal("     ")
                    .append(
                        Component.translatable(
                            this.disconnected ? "electroenergetics.gui.energy_meter.disconnected" : "electroenergetics.gui.energy_meter.connected"
                        )
                    )
                    .withStyle(this.disconnected ? ChatFormatting.RED : ChatFormatting.GREEN)
            );

            for (int k = 0; k < b.poles; k++) {
                double a = k < this.amps.length ? this.amps[k] : 0.0;
                double v = k < this.volts.length ? this.volts[k] : 0.0;
                String name = MultiPoleMeterBlock.poleName(b.poles, k);
                tooltip.add(
                    Component.literal("     ")
                        .append(
                            k == b.poles - 1
                                ? Component.translatable("create_engines_transmission.meter.pole_n", name, String.format("%.2f", a))
                                : Component.translatable("create_engines_transmission.meter.pole", name, String.format("%.2f", a), String.format("%.1f", v))
                        )
                        .withStyle(ChatFormatting.AQUA)
                );
            }

            tooltip.add(
                Component.literal("     ")
                    .append(Component.translatable("create_engines_transmission.meter.power", String.format("%.1f", this.activePower)))
                    .withStyle(ChatFormatting.GOLD)
            );
            tooltip.add(
                Component.literal("     ")
                    .append(Component.translatable("create_engines_transmission.meter.total", String.format("%.3f", this.totalEnergy)))
                    .withStyle(ChatFormatting.GOLD)
            );
            return true;
        } else {
            return false;
        }
    }
}
