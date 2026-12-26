package dev.enginestransmission.compat.offroad;

import com.george_vi.electroenergetics.config.CEEConfigs;
import com.george_vi.electroenergetics.foundation.CEELang;
import com.george_vi.electroenergetics.foundation.RMSHolder;
import com.simibubi.create.api.stress.BlockStressValues;
import dev.enginestransmission.compat.MotorOrder;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.index.OffroadBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The electric motor inside a wheel mount. It turns the wheel by itself, without shafts, and is as strong and takes as much power as
 * Electroenergetics' motor would with the same wheel on its shaft. When the wheel is too heavy for the voltage, it slows down instead of stopping.
 * A mount with wheels on both sides has one for each wheel, side by side on the same wires: they do the same, and only the current is twice as much.
 */
public final class WheelMotor {
    private static final int SEND = 5;
    private final WheelMountBlockEntity mount;
    private final int motors;
    private final WheelMotorSpeed most;
    private final MotorOrder order = new MotorOrder();
    /** The voltage of the supply, whatever part of it the controller lets through. */
    private final RMSHolder voltage = new RMSHolder(3 * CEEConfigs.server().simulationConfig.microTicks.get());
    /** Where the controller wants the vehicle to go. */
    @Nullable
    private Direction to;
    private float speed;
    private double load;
    /** At the contacts now, for the goggles. */
    private double volts;
    private double amps;
    private float sentSpeed;
    private double sentVolts;
    private double sentAmps;

    WheelMotor(WheelMountBlockEntity mount, int motors) {
        this.mount = mount;
        this.motors = motors;
        this.most = new WheelMotorSpeed(mount, motors > 1);
    }

    WheelMotorSpeed setting() {
        return this.most;
    }

    /** The wheel's speed as Create counts it, turns a minute. */
    public float speed() {
        return this.speed;
    }

    public double volts() {
        return this.volts;
    }

    public double amps() {
        return this.amps;
    }

    void run(float part, double most, @Nullable Direction to) {
        Level level = this.mount.getLevel();
        if (level != null) {
            this.order.set(part, most, level);
            this.to = to;
        }
    }

    double supply(double volts) {
        return this.order.supply(this.mount.getLevel(), volts);
    }

    double ohms(double ohms) {
        return this.order.ohms(this.mount.getLevel(), ohms);
    }

    /** Of all its motors together. */
    double ohms() {
        double full = CEEConfigs.server().resistanceValues.motorResistance.get();
        return this.ohms(0.8 * Math.min(full * 6.0, full / Math.max(this.load, 0.05))) / this.motors;
    }

    /** What came to the contacts. */
    void power(double volts, double ohms) {
        this.voltage.add(this.supply(volts));
        this.volts = Math.abs(volts);
        this.amps = this.volts / ohms;
    }

    void tick() {
        Level level = this.mount.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        float rpm = 0.0F;
        this.load = 0.0;
        double v = this.voltage.get();
        if (v >= CEEConfigs.server().voltageValues.motorMinVoltage.get()) {
            double strength = v * v / CEEConfigs.server().resistanceValues.motorResistance.get() * CEEConfigs.server().rotorValues.rotorStressMultiplier.get();
            double weight = BlockStressValues.getImpact(OffroadBlocks.WHEEL_MOUNT.get());
            rpm = this.most.getValue() * this.order.part(level);
            if (weight * rpm > strength) {
                rpm = (float)(strength / weight);
            }

            this.load = strength > 0.0 ? weight * rpm / strength : 0.0;
        }

        this.speed = rpm == 0.0F ? 0.0F : rpm * this.way(level);
        this.send(level);
    }

    /** Forward for the driver, whichever way the wires come; without a controller the wires decide. */
    private int way(Level level) {
        Direction facing = this.mount.getBlockState().getValue(WheelMountBlock.HORIZONTAL_FACING);
        if (this.to != null && this.to.getAxis() != facing.getAxis() && this.order.given(level)) {
            // This is where a wheel mount pushes when its speed is above zero.
            return this.to == (facing.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.WEST) ? 1 : -1;
        }

        return this.voltage.getSigned() < 0.0 ? -1 : 1;
    }

    private void send(Level level) {
        boolean turned = this.speed == 0.0F != (this.sentSpeed == 0.0F) || this.speed * this.sentSpeed < 0.0F;
        boolean changed = Math.abs(this.speed - this.sentSpeed) > 0.5F
            || Math.abs(this.volts - this.sentVolts) > Math.max(1.0, this.volts * 0.02)
            || Math.abs(this.amps - this.sentAmps) > Math.max(0.1, this.amps * 0.05);
        if (turned || changed && level.getGameTime() % SEND == 0L) {
            this.sentSpeed = this.speed;
            this.sentVolts = this.volts;
            this.sentAmps = this.amps;
            this.mount.sendData();
        }
    }

    void write(CompoundTag tag, boolean clientPacket) {
        this.order.write(tag, this.mount.getLevel());
        if (clientPacket) {
            tag.putFloat("MotorSpeed", this.speed);
            tag.putFloat("MotorVolts", (float)this.volts);
            tag.putFloat("MotorAmps", (float)this.amps);
        }
    }

    void read(CompoundTag tag, boolean clientPacket) {
        this.order.read(tag);
        if (clientPacket) {
            this.speed = tag.getFloat("MotorSpeed");
            this.volts = tag.getFloat("MotorVolts");
            this.amps = tag.getFloat("MotorAmps");
        }
    }

    void describe(List<Component> tooltip) {
        String p = "create_engines_transmission.motor_mount.goggles.";
        tooltip.add(line(Component.translatable(p + "title"), ChatFormatting.WHITE));
        double v = Math.round(this.volts);
        if (v < 1.0) {
            tooltip.add(line(Component.translatable(p + "no_voltage"), ChatFormatting.GRAY));
        } else {
            tooltip.add(line(Component.translatable(p + "speed", Math.round(Math.abs(this.speed)), this.most.getValue()), ChatFormatting.AQUA));
            tooltip.add(
                line(
                    CEELang.formatVoltage(this.volts)
                        .component()
                        .append(", ")
                        .append(CEELang.formatAmperage(this.amps).component())
                        .append(", ")
                        .append(CEELang.formatPower(this.volts * this.amps).component()),
                    ChatFormatting.AQUA
                )
            );
        }
    }

    private static Component line(Component text, ChatFormatting colour) {
        return Component.literal("    ").append(text).withStyle(colour);
    }

    /** From 0 to 1: how fast it turns, for its hum. */
    float pace() {
        return Mth.clamp(Math.abs(this.speed) / 256.0F, 0.0F, 1.0F);
    }
}
