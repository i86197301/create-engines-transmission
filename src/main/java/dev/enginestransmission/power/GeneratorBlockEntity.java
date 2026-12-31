package dev.enginestransmission.power;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.enginestransmission.engine.Turbines;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class GeneratorBlockEntity extends TurningBlockEntity implements IHaveGoggleInformation {
    final PowerOutput output = new PowerOutput(48);
    int wires;

    public GeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public Axis axis() {
        return this.getBlockState().getValue(GeneratorBlock.FACING).getAxis();
    }

    private int magnet() {
        return this.getBlockState().getValue(GeneratorBlock.MAGNET);
    }

    @Override
    public double demand(double rpm) {
        return GeneratorMath.block(this.magnet(), this.wires, rpm);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && !this.level.isClientSide && this.output.tick(this.level, this.worldPosition, this.demand(Math.abs(this.rpm())))) {
            this.sendData();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String k = "create_engines_transmission.goggles.";
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));
        tooltip.add(PowerShaftBlockEntity.speed(this.rpm()));
        tooltip.add(
            Component.literal("    ")
                .append(this.magnet() == 0 ? Component.translatable(k + "no_magnet") : Component.translatable(k + "magnet", Turbines.name(this.magnet())))
                .append(", ")
                .append(Component.translatable(k + "wires", this.wires, GeneratorMath.MOST_WIRES))
                .withStyle(ChatFormatting.GOLD)
        );
        this.output.tooltip(tooltip);
        return true;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Wires", this.wires);
        this.output.write(tag, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.wires = tag.getInt("Wires");
        this.output.read(tag, clientPacket);
    }
}
