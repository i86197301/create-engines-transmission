package dev.enginestransmission.power;

import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesBlock;
import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesBlockEntity;
import com.george_vi.electroenergetics.content.rotor.AlternatorBrushesDevice;
import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Alternator Brushes of Electroenergetics on the mod's own shaft line. The line goes on through them, and they take the current off all the
 * rotors that are on it. Each pair of brushes has one of these, a mixin puts it there. On an alternator of Electroenergetics it does nothing.
 */
public final class Brushes {
    private static final int LOOKS = 10;
    /** As fast as it is drawn at most, RPM of Create: faster turns could not be seen. */
    private static final float FASTEST_DRAWN = 360.0F;
    private boolean looked;
    private double watts;
    private double volts;
    private double amps;
    private double shownAmps;
    private float rpm;
    private int rotors;
    private int coils;
    private int wires;
    /** How many share the line, with this one. */
    private int sharing = 1;

    /** Whether that is such a pair of brushes and lets a line along this axis through. */
    static boolean in(@Nullable BlockEntity be, Axis axis) {
        return be instanceof AlternatorBrushesBlockEntity
            && be.getBlockState().getBlock() instanceof AlternatorBrushesBlock
            && be.getBlockState().getValue(AlternatorBrushesBlock.FACING).getAxis() == axis;
    }

    /** On the server, after the brushes have looked for rotors of Electroenergetics. */
    public void tick(AlternatorBrushesBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level) || !(be.getBlockState().getBlock() instanceof AlternatorBrushesBlock)) {
            return;
        }

        BlockPos pos = be.getBlockPos();
        boolean changed = false;
        if (!this.looked || level.getGameTime() % LOOKS == Math.floorMod(pos.hashCode(), LOOKS)) {
            this.looked = true;
            changed = this.look(level, pos, be.getBlockState().getValue(AlternatorBrushesBlock.FACING).getAxis());
        }

        AlternatorBrushesDevice d = this.rotors > 0 ? DevicesSavedData.load(level).getDevice(pos, AlternatorBrushesDevice.class) : null;
        if (d != null) {
            d.voltage = (float)this.volts;
            d.stress = (float)this.watts;
            d.otherBrush = null;
        }

        if (changed) {
            be.sendData();
        }
    }

    private boolean look(Level level, BlockPos pos, Axis axis) {
        double watts = 0.0;
        double volts = 0.0;
        float rpm = 0.0F;
        int rotors = 0;
        int coils = 0;
        int wires = 0;
        int sharing = 1;
        Set<BlockPos> seen = new HashSet<>();
        // Where the brushes of this line are, and the rotors that these ones reach with what each gives: blocks from here.
        List<Integer> brushes = new ArrayList<>(List.of(0));
        List<Integer> places = new ArrayList<>();
        List<Double> powers = new ArrayList<>();

        for (AxisDirection way : AxisDirection.values()) {
            Direction along = Direction.fromAxisAndDirection(axis, way);
            BlockPos p = pos;

            // Twice as far as they reach: other brushes there may reach the same rotors from their other side.
            for (int i = 1; i <= 2 * LineEnd.LONGEST; i++) {
                p = p.relative(along);
                BlockEntity be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
                if (in(be, axis)) {
                    brushes.add(i * way.getStep());
                    continue;
                }

                if (!(be instanceof TurningBlockEntity part) || part.axis() != axis) {
                    break;
                }

                if (i > LineEnd.LONGEST) {
                    continue;
                }

                if (rpm == 0.0F) {
                    rpm = part.rpm();
                }

                if (!(part instanceof PowerShaftBlockEntity rotor) || rotor.magnet() == 0) {
                    continue;
                }

                rotors++;
                float turns = Math.abs(rotor.rpm());
                double gives = rotor.demand(turns);
                places.add(i * way.getStep());
                powers.add(gives);
                if (gives > 0.0) {
                    volts = Math.max(volts, rotor.volts(turns));
                }

                for (Vec3i to : StatorCoilBlock.around(axis)) {
                    BlockPos c = p.offset(to);
                    BlockState coil = seen.contains(c) ? null : StatorCoilBlock.beside(level, p, axis, to);
                    if (coil != null) {
                        seen.addAll(StatorCoilBlock.pieces(level, c));
                        coils++;
                        wires += StatorCoilBlock.wires(level, c);
                    }
                }
            }
        }

        // Every rotor is shared by all the brushes that reach it, so that together they never give more than it takes to turn it.
        for (int i = 0; i < places.size(); i++) {
            int place = places.get(i);
            int near = (int)brushes.stream().filter(b -> Math.abs(b - place) <= LineEnd.LONGEST).count();
            watts += powers.get(i) / near;
            sharing = Math.max(sharing, near);
        }

        // What is left in the brushes after a stop goes out at the last voltage.
        volts = volts > 0.0 ? volts : this.volts;
        boolean changed = watts != this.watts
            || volts != this.volts
            || rpm != this.rpm
            || rotors != this.rotors
            || coils != this.coils
            || wires != this.wires
            || sharing != this.sharing
            || Math.abs(this.amps - this.shownAmps) > Math.max(0.1, 0.01 * this.shownAmps);
        this.watts = watts;
        this.volts = volts;
        this.rpm = rpm;
        this.rotors = rotors;
        this.coils = coils;
        this.wires = wires;
        this.sharing = sharing;
        this.shownAmps = this.amps;
        return changed;
    }

    /** What the grid takes, from the simulation. */
    public void amps(double amps) {
        this.amps = Math.abs(amps);
    }

    /** How fast the shaft in the brushes is drawn, RPM of Create; 0 = as Create itself turns it. */
    public float drawn() {
        return Mth.clamp(this.rpm, -FASTEST_DRAWN, FASTEST_DRAWN);
    }

    /** False if the brushes are not on a rotor of this mod: then they show what they always do. */
    public boolean tooltip(List<Component> tooltip, float voltage) {
        if (this.rotors == 0) {
            return false;
        }

        String k = "create_engines_transmission.goggles.";
        tooltip.add(Component.literal("    ").append(Component.translatable(k + "structure")));
        tooltip.add(
            this.coils == 0
                ? Component.literal("    ").append(Component.translatable(k + "no_coils")).withStyle(ChatFormatting.RED)
                : Component.literal("    ").append(Component.translatable(k + "structure_parts", this.rotors, this.coils, this.wires)).withStyle(ChatFormatting.GOLD)
        );
        tooltip.add(PowerShaftBlockEntity.speed(this.rpm));
        if (this.rpm == 0.0F) {
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "rotor_stands")).withStyle(ChatFormatting.GOLD));
        }

        if (this.sharing > 1) {
            tooltip.add(Component.literal("    ").append(Component.translatable(k + "brushes", this.sharing)).withStyle(ChatFormatting.GRAY));
        }

        double now = this.watts > 0.0 ? this.volts : 0.0;
        tooltip.add(
            Component.literal("    ")
                .append(
                    Component.translatable(k + "gives_own", Math.round(now), GeneratorMath.number(now == 0.0 ? 0.0 : this.watts / now), GeneratorMath.kw(this.watts))
                )
                .withStyle(ChatFormatting.AQUA)
        );
        double out = Math.abs(voltage);
        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable(k + "output_own", Math.round(out), GeneratorMath.number(this.shownAmps), GeneratorMath.kw(out * this.shownAmps)))
                .withStyle(ChatFormatting.GRAY)
        );
        return true;
    }

    public void write(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putDouble("Watts", this.watts);
        t.putDouble("Volts", this.volts);
        t.putDouble("Amps", this.shownAmps);
        t.putFloat("Rpm", this.rpm);
        t.putIntArray("Parts", new int[]{this.rotors, this.coils, this.wires, this.sharing});
        tag.put("OwnLine", t);
    }

    public void read(CompoundTag tag) {
        CompoundTag t = tag.getCompound("OwnLine");
        int[] parts = t.getIntArray("Parts");
        boolean whole = parts.length == 4;
        this.watts = t.getDouble("Watts");
        this.volts = t.getDouble("Volts");
        this.shownAmps = t.getDouble("Amps");
        this.rpm = t.getFloat("Rpm");
        this.rotors = whole ? parts[0] : 0;
        this.coils = whole ? parts[1] : 0;
        this.wires = whole ? parts[2] : 0;
        this.sharing = whole ? parts[3] : 1;
    }

    /** Next to a line they are put on along it, whichever way the player looks, as next to a rotor of Electroenergetics. */
    public static BlockState placed(BlockState state, BlockPlaceContext ctx) {
        if (state == null || ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()) {
            return state;
        }

        for (Direction d : Direction.values()) {
            BlockState s = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
            if (s.getBlock() instanceof PowerShaftBlock && s.getValue(PowerShaftBlock.AXIS) == d.getAxis()
                || s.getBlock() instanceof ReducerBlock && s.getValue(ReducerBlock.FACING) == d.getOpposite()) {
                return state.setValue(AlternatorBrushesBlock.FACING, d.getOpposite())
                    .setValue(AlternatorBrushesBlock.ROLL, d.getAxis() == Axis.Y && ctx.getHorizontalDirection().getAxis() == Axis.X);
            }
        }

        return state;
    }
}
