package dev.enginestransmission.compat.offroad;

import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.compat.ControlledMotor;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wheel mount with an electric motor of its own. Its contacts are nodes 0 and 1, as on Electroenergetics' motors. */
public interface MotorMount extends ControlledMotor {
    int CONTACTS = 2;
    /** Slantwise out of the upper corners at the back, so that a block behind, beside or above hides none; on a mount whose wheel is on the north side, 1/16 of a block. */
    double[][] PLACES = new double[][]{{-0.8, 16.8, 13.4}, {16.8, 16.8, 13.4}};

    WheelMotor motor();

    @Override
    default void engines_transmission$run(float part, double most, @Nullable Direction to) {
        this.motor().run(part, most, to);
    }

    @Override
    default double engines_transmission$supply(double volts) {
        return this.motor().supply(volts);
    }

    @Override
    default double engines_transmission$ohms(double ohms) {
        return this.motor().ohms(ohms);
    }

    static Map<Integer, Vec3> contacts(BlockState state) {
        return Map.of(0, contact(state, 0), 1, contact(state, 1));
    }

    static Vec3 contact(BlockState state, int node) {
        return WiredMountBlock.place(PLACES[node], state);
    }

    static MutableComponent label(int node) {
        return Component.translatable("create_engines_transmission.motor_mount.contact", node + 1);
    }

    static boolean accessible(Level level) {
        return !ThrottleCable.holdingCable(level);
    }
}
