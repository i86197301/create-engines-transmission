package dev.enginestransmission.power;

import com.george_vi.electroenergetics.CEEItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.enginestransmission.engine.Turbines;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class PowerShaftBlockEntity extends TurningBlockEntity implements IHaveGoggleInformation {
    private static final int LETS_GO = 20;
    private static final int LOOKS = 10;
    private long held = -1L;
    /** From the first builds of 0.4.0, where wires went from shaft to shaft through the air: they drop. */
    private int oldWires;
    /** The grade of every magnet in the order they were put on. */
    private int[] grades = new int[0];
    private double amps;
    private long ampsTime = -1L;

    public PowerShaftBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    boolean bare() {
        return this.magnet() == 0;
    }

    /** What the coils around this section of a rotor add up to. */
    private double amps() {
        long now = this.level.getGameTime();
        if (this.ampsTime < 0L || now - this.ampsTime >= LOOKS || now < this.ampsTime) {
            this.ampsTime = now;
            this.amps = 0.0;

            for (Vec3i to : StatorCoilBlock.around(this.axis())) {
                BlockState coil = StatorCoilBlock.beside(this.level, this.worldPosition, this.axis(), to);
                if (coil != null) {
                    this.amps += GeneratorMath.amps(StatorCoilBlock.wires(this.level, this.worldPosition.offset(to)));
                }
            }
        }

        return this.amps;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.oldWires > 0) {
            tag.putInt("OldWires", this.oldWires);
        }

        if (this.grades.length > 0) {
            tag.putIntArray("Magnets", this.grades);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.oldWires = tag.getInt("OldWires");
        this.grades = Arrays.stream(tag.getIntArray("Magnets")).map(mk -> Math.clamp(mk, 1, 3)).limit(GeneratorMath.MOST_MAGNETS).toArray();
        ListTag list = tag.getList("Links", Tag.TAG_INT_ARRAY);

        for (int i = 0; i < list.size(); i++) {
            int[] k = list.getIntArray(i);
            // Both ends knew of the wires, only one gives them back.
            if (k.length >= 4 && this.worldPosition.asLong() < this.worldPosition.offset(k[0], k[1], k[2]).asLong()) {
                this.oldWires += Math.clamp(k[3], 1, GeneratorMath.MOST_WIRES);
            }
        }
    }

    /** A reducer has it in its line, turning or not. */
    void hold() {
        this.held = this.level.getGameTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && !this.level.isClientSide && this.getBlockState().getValue(PowerShaftBlock.WIRES) + this.oldWires > 0) {
            Block.popResource(
                this.level, this.worldPosition, CEEItems.COPPER_WIRE.asStack(this.getBlockState().getValue(PowerShaftBlock.WIRES) + this.oldWires)
            );
            this.oldWires = 0;
            this.setChanged();
            this.level.setBlock(this.worldPosition, this.getBlockState().setValue(PowerShaftBlock.WIRES, 0), 3);
        } else if (this.level != null && !this.level.isClientSide && this.bare()) {
            long since = this.level.getGameTime() - this.held;
            if (this.held < 0L || since < 0L) {
                this.hold();
            } else if (since > LETS_GO) {
                this.level.setBlock(this.worldPosition, PowerShaftBlock.createShaft(this.getBlockState()), 3);
            }
        }
    }

    @Override
    public Axis axis() {
        return this.getBlockState().getValue(PowerShaftBlock.AXIS);
    }

    /** The best grade on it, 0 = no magnets. */
    public int magnet() {
        return this.getBlockState().getValue(PowerShaftBlock.MAGNET);
    }

    public int magnets() {
        return this.magnet() == 0 ? 0 : this.getBlockState().getValue(PowerShaftBlock.MAGNETS);
    }

    /** The grade of every magnet. Before they could be mixed, only the block knew of them: so many of one grade. */
    public int[] grades() {
        int count = this.magnets();
        if (this.grades.length == count) {
            return this.grades;
        }

        int[] same = new int[count];
        Arrays.fill(same, this.magnet());
        return same;
    }

    void setGrades(int[] grades) {
        this.grades = grades;
        this.setChanged();
        this.sendData();
    }

    /** Between the ends of this section when it turns so fast. */
    double volts(double rpm) {
        return rpm * GeneratorMath.voltsPerTurn(this.grades());
    }

    int oldWires() {
        return this.oldWires;
    }

    @Override
    public double demand(double rpm) {
        return this.magnet() == 0 || this.level == null ? 0.0 : this.volts(rpm) * this.amps();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String k = "create_engines_transmission.goggles.";
        tooltip.add(Component.literal("    ").append((this.bare() ? AllBlocks.SHAFT.get() : this.getBlockState().getBlock()).getName()));
        if (this.magnet() > 0) {
            double at = this.turning() ? Math.abs(this.rpm()) : GeneratorMath.TOP_RPM;
            double volts = this.volts(at);
            double watts = this.demand(at);
            int[] grades = this.grades();
            String kinds = IntStream.of(3, 2, 1)
                .filter(mk -> Arrays.stream(grades).anyMatch(g -> g == mk))
                .mapToObj(mk -> Arrays.stream(grades).filter(g -> g == mk).count() + " x " + Turbines.name(mk))
                .collect(Collectors.joining(", "));
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "rotor", grades.length, GeneratorMath.MOST_MAGNETS, kinds)).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "rotor_volts", GeneratorMath.exact(GeneratorMath.voltsPerTurn(grades)))).withStyle(ChatFormatting.AQUA));
            if (watts <= 0.0) {
                tooltip.add(Component.literal("    ").append(Component.translatable(k + "no_coils")).withStyle(ChatFormatting.RED));
            }

            tooltip.add(Component.literal("    ").append(Component.translatable(k + "section", Math.round(volts), GeneratorMath.number(watts / volts), GeneratorMath.kw(watts), Math.round(at)))
                    .withStyle(ChatFormatting.GRAY));
            if (!this.turning()) {
                tooltip.add(Component.literal("    ").append(Component.translatable(k + "rotor_stands")).withStyle(ChatFormatting.GOLD));
            }
        }

        tooltip.add(speed(this.rpm()));
        return true;
    }

    static Component speed(float rpm) {
        return Component.literal("    ")
            .append(Component.translatable("create_engines_transmission.goggles.own_speed", Math.round(Math.abs(rpm))))
            .withStyle(rpm != 0.0F ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
    }
}
