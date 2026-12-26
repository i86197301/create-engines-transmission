package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlockEntity;
import com.george_vi.electroenergetics.foundation.electrical_properties.AccumulatorProperties;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class BigAccumulatorBlockEntity extends AccumulatorBlockEntity {
    private int volts1 = 48;
    private int volts2 = 48;

    public BigAccumulatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int cellVolts(int cell) {
        if (this.getBlockState().getBlock() instanceof BigAccumulatorBlock b) {
            return b.volts;
        } else {
            return cell == 2 ? this.volts2 : this.volts1;
        }
    }

    public int size() {
        return this.getBlockState().getBlock() instanceof BigAccumulatorBlock b ? b.size() : 1;
    }

    public void setCellVolts(int v1, int v2) {
        if (v1 != this.volts1 || v2 != this.volts2) {
            this.volts1 = v1;
            this.volts2 = v2;
            this.setChanged();
            if (this.level != null && !this.level.isClientSide) {
                this.sendData();
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Volts1", this.volts1);
        tag.putInt("Volts2", this.volts2);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int v1 = tag.contains("Volts1") ? tag.getInt("Volts1") : 48;
        int v2 = tag.contains("Volts2") ? tag.getInt("Volts2") : v1;
        boolean changed = v1 != this.volts1 || v2 != this.volts2;
        this.volts1 = v1;
        this.volts2 = v2;
        if (changed && clientPacket && this.level != null && this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = this.getBlockState();
        HitResult hit = Minecraft.getInstance().hitResult;
        boolean first = true;
        if (hit != null && state.getValue(AccumulatorBlock.STACK).isDouble()) {
            boolean roll = state.getValue(AccumulatorBlock.ROLL);
            first = AccumulatorBlock.clickedOnFirst(
                    roll, state.getValue(AccumulatorBlock.FACING), hit.getLocation().subtract(Vec3.atLowerCornerOf(this.worldPosition))
                )
                ^ roll;
        }

        int volts = this.cellVolts(first ? 1 : 2);
        double capacity = Accumulators.capacity(volts, this.size());
        double charge = first ? this.cell1Charge : this.cell2Charge;
        double nominal = AccumulatorProperties.getNominalCharge();
        double wh = AccumulatorProperties.energyFromSOC(charge, volts, nominal) * capacity;
        double full = AccumulatorProperties.energyFromSOC(nominal, volts, nominal) * capacity;
        double ah = Accumulators.ampHours(volts, this.size());
        tooltip.add(
            Component.literal("    ").append(Component.translatable("create_engines_transmission.accumulator.goggles", volts)).withStyle(ChatFormatting.WHITE)
        );
        tooltip.add(
            Component.literal("     ")
                .append(
                    Component.translatable(
                        "create_engines_transmission.accumulator.ah",
                        String.format("%.1f", ah * charge / nominal),
                        String.format("%.0f", ah),
                        String.format("%.0f", charge / nominal * 100.0)
                    )
                )
                .withStyle(ChatFormatting.AQUA)
        );
        tooltip.add(
            Component.literal("     ")
                .append(Component.translatable("create_engines_transmission.accumulator.energy", energy(wh), energy(full)))
                .withStyle(ChatFormatting.AQUA)
        );
        return true;
    }

    static String energy(double wh) {
        if (wh >= 1000000.0) {
            return String.format("%.2f MWh", wh / 1000000.0);
        } else {
            return wh >= 1000.0 ? String.format("%.1f kWh", wh / 1000.0) : String.format("%.0f Wh", wh);
        }
    }
}
