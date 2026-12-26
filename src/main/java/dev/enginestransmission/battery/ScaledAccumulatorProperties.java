package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.foundation.electrical_properties.AccumulatorProperties;

public class ScaledAccumulatorProperties extends AccumulatorProperties {
    public double capacity = 1.0;

    @Override
    public void afterTick(double[] allVoltages, int n1, int n2, int microTick, int totalMicroTicks) {
        double before = this.storedCharge;
        super.afterTick(allVoltages, n1, n2, microTick, totalMicroTicks);
        this.storedCharge = Math.max(0.0, Math.min(getNominalCharge(), before + (this.storedCharge - before) / this.capacity));
    }
}
