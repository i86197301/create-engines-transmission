package dev.enginestransmission.power;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** The electric end of a generator: the voltage it is set to, what it could give now and what is taken from it. */
final class PowerOutput {
    int volts;
    double watts;
    private double shownVolts;
    private double shownAmps;

    PowerOutput(int volts) {
        this.volts = volts;
    }

    /** Hands the numbers over to the simulation. True if the player should see new ones. */
    boolean tick(Level level, BlockPos pos, double watts) {
        boolean changed = watts != this.watts;
        this.watts = watts;
        PowerSourceDevice d = PowerSourceDevice.at(level, pos);
        if (d == null) {
            return changed;
        }

        d.set(watts, this.volts);
        if (level.getGameTime() % 10L == 0L
            && (Math.abs(d.volts() - this.shownVolts) > 0.5 || Math.abs(d.amps() - this.shownAmps) > Math.max(0.1, 0.01 * this.shownAmps))) {
            this.shownVolts = d.volts();
            this.shownAmps = d.amps();
            changed = true;
        }

        return changed;
    }

    void tooltip(List<Component> tooltip) {
        String k = "create_engines_transmission.goggles.";
        tooltip.add(Component.literal("    ").append(Component.translatable(k + "gives", GeneratorMath.kw(this.watts))).withStyle(ChatFormatting.AQUA));
        tooltip.add(
            Component.literal("    ")
                .append(
                    Component.translatable(
                        k + "output",
                        String.format("%.0f", this.shownVolts),
                        this.volts,
                        String.format("%.1f", this.shownAmps),
                        GeneratorMath.kw(Math.abs(this.shownVolts * this.shownAmps))
                    )
                )
                .withStyle(ChatFormatting.GRAY)
        );
    }

    void write(CompoundTag tag, boolean clientPacket) {
        tag.putInt("Volts", this.volts);
        if (clientPacket) {
            tag.putDouble("Watts", this.watts);
            tag.putDouble("ShownVolts", this.shownVolts);
            tag.putDouble("ShownAmps", this.shownAmps);
        }
    }

    void read(CompoundTag tag, boolean clientPacket) {
        if (tag.contains("Volts")) {
            this.volts = tag.getInt("Volts");
        }

        if (clientPacket) {
            this.watts = tag.getDouble("Watts");
            this.shownVolts = tag.getDouble("ShownVolts");
            this.shownAmps = tag.getDouble("ShownAmps");
        }
    }
}
