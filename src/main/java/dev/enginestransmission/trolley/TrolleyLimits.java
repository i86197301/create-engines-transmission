package dev.enginestransmission.trolley;

import dev.enginestransmission.ETConfig;

public record TrolleyLimits(double length, double longest, float pitch, float yaw, double rope) {
    public static TrolleyLimits get() {
        return new TrolleyLimits(
            ETConfig.POLE_LENGTH.get(),
            ETConfig.POLE_LONGEST.get(),
            ETConfig.POLE_PITCH.get().floatValue(),
            ETConfig.POLE_YAW.get().floatValue(),
            ETConfig.ROPE_LENGTH.get()
        );
    }
}
