package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.foundation.electrical_properties.AccumulatorProperties;

public final class Accumulators {
    public static final double CEE_VOLTS = 24.0;
    public static final double CEE_RESISTANCE = 0.1;
    public static final int SMALL = 1;
    public static final int ONE_BLOCK = 2;
    public static final int TWO_BLOCKS = 4;

    private Accumulators() {
    }

    public static double capacity(int volts, int size) {
        return volts / 24.0 * size;
    }

    public static double resistance(int size) {
        return 0.1 / size;
    }

    public static double ampHours(int volts, int size) {
        return capacity(volts, size) * AccumulatorProperties.getNominalCharge() / 3600.0;
    }
}
