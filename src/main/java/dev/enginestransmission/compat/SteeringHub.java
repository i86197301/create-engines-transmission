package dev.enginestransmission.compat;

/** A wheel mount that a steering wheel turns through a cable. */
public interface SteeringHub {
    /** As its place on the vehicle asks: ahead of the straight wheels with the steering wheel, behind them the other way. */
    int BY_PLACE = 0;
    int WITH_WHEEL = 1;
    int OPPOSITE = -1;
    /** The mount has two eyes: one at the back and one on top. A cable on either turns it. */
    int EYES = 2;

    /** Which way the mount was told to turn: one of the above. */
    int turning();

    /** The number of the first eye among the mount's nodes; the other one comes after it. */
    default int firstEye() {
        return 0;
    }
}
