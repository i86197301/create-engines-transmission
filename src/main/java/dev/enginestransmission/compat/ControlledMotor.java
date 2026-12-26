package dev.enginestransmission.compat;

import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/** An electric motor that a motor controller can drive. */
public interface ControlledMotor {
    /**
     * The controller gives the motor this part of its supply; most = the highest voltage of that supply; to = where the vehicle has to go, null
     * if the controller can't tell.
     */
    void engines_transmission$run(float part, double most, @Nullable Direction to);

    /** The voltage of the supply behind what comes to the motor. */
    double engines_transmission$supply(double volts);

    /** The motor's resistance at a lowered voltage: it takes as much power for its work as it would at the full one. */
    double engines_transmission$ohms(double ohms);
}
