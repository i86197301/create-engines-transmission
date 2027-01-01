package dev.enginestransmission.power;

import com.george_vi.electroenergetics.config.CEEConfigs;
import dev.enginestransmission.ETConfig;
import dev.enginestransmission.registry.ETItems;
import net.minecraft.world.item.ItemStack;

/** How much the generators give. */
public final class GeneratorMath {
    public static final int MOST_WIRES = 8;
    /** Plates on one shaft. */
    public static final int MOST_MAGNETS = 8;
    /** The speed at which the generator block gives what is written here, the mod's own RPM. Twice as fast is twice as much. */
    public static final int RATED_RPM = 128 * TurningBlockEntity.PER_CREATE;
    /** As fast as the mod's own shafts turn behind a reducer when Create turns as fast as it can. */
    public static final int TOP_RPM = 256 * TurningBlockEntity.PER_CREATE;
    /** The generator that is one block, without a magnet and wires of its own, watts. */
    public static final double BLOCK_WATTS = 8000.0;
    /** How many times stronger the generator block gets with every next grade of magnets. */
    public static final double BLOCK_STEP = 2.5;
    /** What one magnet gives for one turn a minute, volts: Mk. I, II and III. */
    private static final double[] MAGNET_VOLTS = new double[]{0.05, 0.16, 0.5};
    public static final int[] VOLTS = new int[]{24, 48, 96, 192, 384, 600, 768, 1536, 3000};

    private GeneratorMath() {
    }

    public static int magnet(ItemStack stack) {
        for (int mk = 1; mk <= 3; mk++) {
            if (stack.is(ETItems.MAGNETS.get(mk - 1).get())) {
                return mk;
            }
        }

        return 0;
    }

    public static ItemStack magnetStack(int mk, int count) {
        return new ItemStack(ETItems.MAGNETS.get(Math.clamp(mk, 1, 3) - 1).get(), count);
    }

    /**
     * What the magnets on a shaft give for one turn a minute, volts. Each adds its own: Mk. I 0.05, Mk. II 0.16, Mk. III 0.5. So eight Mk. III
     * give 4, which is 61440 V at the top speed.
     */
    public static double voltsPerTurn(int[] grades) {
        double volts = 0.0;

        for (int mk : grades) {
            volts += MAGNET_VOLTS[Math.clamp(mk, 1, 3) - 1];
        }

        return volts;
    }

    /** Up to three digits behind the point, and no zeros at the end. */
    public static String exact(double x) {
        return String.format("%.3f", x).replaceAll("[.,]?0+$", "");
    }

    /** The volts come from the speed and the magnets, the amperes from the wires: that is what they give along one block of a rotor. */
    public static double amps(int wires) {
        return wires * ETConfig.value(ETConfig.WIRE_AMPS) * ETConfig.value(ETConfig.GENERATOR_POWER);
    }

    public static String number(double x) {
        return Math.abs(x - Math.rint(x)) < 0.05 ? String.valueOf(Math.round(x)) : String.format("%.1f", x);
    }

    /** 8 kW bare, two and a half times as much with every next grade of magnets, and up to twice as much again with wires. */
    public static double block(int mk, int wires, double rpm) {
        return BLOCK_WATTS * rpm / RATED_RPM * Math.pow(BLOCK_STEP, mk) * (1.0 + (double)wires / MOST_WIRES) * ETConfig.value(ETConfig.GENERATOR_POWER);
    }

    /** Stress units for one watt: the same as for the alternators of Electroenergetics. */
    public static double stressPerWatt() {
        try {
            return CEEConfigs.server().rotorValues.rotorStressMultiplier.getF();
        } catch (IllegalStateException | NullPointerException notLoaded) {
            return 1.0;
        }
    }

    public static int nextVolts(int volts, boolean back) {
        int at = 0;

        for (int i = 0; i < VOLTS.length; i++) {
            if (VOLTS[i] == volts) {
                at = i;
            }
        }

        return VOLTS[Math.floorMod(at + (back ? -1 : 1), VOLTS.length)];
    }

    public static String kw(double watts) {
        double k = watts / 1000.0;
        return k >= 100.0 || k == Math.rint(k) ? String.valueOf(Math.round(k)) : String.format("%.1f", k);
    }
}
