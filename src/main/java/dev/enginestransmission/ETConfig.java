package dev.enginestransmission;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

public final class ETConfig {
    public static final ModConfigSpec SPEC;
    public static final DoubleValue POLE_LENGTH;
    public static final DoubleValue POLE_LONGEST;
    public static final DoubleValue POLE_PITCH;
    public static final DoubleValue POLE_YAW;
    public static final DoubleValue ROPE_LENGTH;
    public static final DoubleValue ROPE_SPEED;
    public static final DoubleValue INSERT_LIFE;
    public static final DoubleValue CERTAIN_EXCESS;
    public static final DoubleValue STEERED_ANGLE;
    public static final DoubleValue ENGINE_POWER;
    public static final DoubleValue ENGINE_FUEL;
    public static final DoubleValue GENERATOR_POWER;
    public static final DoubleValue WIRE_AMPS;
    public static final Map<Integer, DoubleValue> SWITCH_KMH = new LinkedHashMap<>();
    public static final Map<Integer, DoubleValue> CROSSING_KMH = new LinkedHashMap<>();
    public static final Map<Integer, DoubleValue> CURVE_KMH = new LinkedHashMap<>();

    private ETConfig() {
    }

    public static double value(DoubleValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static double kmh(DoubleValue v) {
        return value(v) / 3.6;
    }

    static {
        Builder b = new Builder();
        b.comment("Trolley poles").push("trolley_poles");
        POLE_LENGTH = b.comment("Length of a pole, blocks").defineInRange("poleLength", 5.0, 3.0, 8.0);
        POLE_LONGEST = b.comment("Longest pole with sections put on, blocks (a section adds 1, 2 or 3 blocks)").defineInRange("longestPole", 12.0, 3.0, 24.0);
        POLE_PITCH = b.comment("How steep a pole can stand, degrees: with 5 blocks of length, 60 reaches a wire about 5 blocks over the roof")
            .defineInRange("maxPitch", 60.0, 20.0, 80.0);
        POLE_YAW = b.comment("How far a pole can swing to either side, degrees").defineInRange("maxSwing", 60.0, 15.0, 85.0);
        ROPE_LENGTH = b.comment("Longest rope, blocks").defineInRange("longestRope", 24.0, 4.0, 48.0);
        ROPE_SPEED = b.comment("How fast a rope in the hand is pulled in or let out, blocks per tick").defineInRange("ropeSpeed", 0.1, 0.02, 0.5);
        INSERT_LIFE = b.comment(
                "The graphite insert in a pole's head is worn out after so many blocks along the wire without current, sooner with it; 0 = never"
            )
            .defineInRange("insertLife", 20000.0, 0.0, 1.0E7);
        b.pop();
        b.comment(
                "Speed at which poles fly off the wire in crossings, curves and switches of the overhead line. Each pole is thrown off for itself.",
                "Up to the safe speed: never. Above it the chance grows evenly and is certain at safe speed * (1 + certainExcess)."
            )
            .push("overhead_line");

        for (int n = 3; n <= 7; n += 2) {
            CROSSING_KMH.put(
                n,
                b.comment("Safe speed on a crossing " + n + " blocks long, km/h (1 block per second = 3.6 km/h)")
                    .defineInRange(n == 3 ? "crossingKmh" : "crossing" + n + "Kmh", 45.0 + 15 * n, 1.0, 700.0)
            );
        }

        int[] radii = new int[]{3, 5, 7, 8, 12, 16, 20};
        int[] curveKmh = new int[]{30, 45, 60, 65, 80, 95, 105};

        for (int i = 0; i < radii.length; i++) {
            CURVE_KMH.put(
                radii[i],
                b.comment("Safe speed on a curve with a radius of " + radii[i] + " blocks, km/h").defineInRange("curve" + radii[i] + "Kmh", curveKmh[i], 1.0, 700.0)
            );
        }

        for (int v : new int[]{20, 40, 60, 80}) {
            SWITCH_KMH.put(v, b.comment("Safe speed on the " + v + " km/h switch, km/h").defineInRange("switch" + v + "Kmh", v, 1.0, 700.0));
        }

        CERTAIN_EXCESS = b.comment("How far over the safe speed a pole is thrown off for certain: 1 = at twice the safe speed, 0.5 = at one and a half times")
            .defineInRange("certainExcess", 1.0, 0.05, 20.0);
        b.pop();
        b.comment("Driving").push("driving");
        STEERED_ANGLE = b.comment("How far steered wheel mounts turn at a full turn of the steering wheel, degrees")
            .defineInRange("steeredWheelAngle", 40.0, 10.0, 60.0);
        b.pop();
        b.comment("Engines").push("engines");
        ENGINE_POWER = b.comment("How strong the engines are: 1 = as usual, 2 = twice the stress units").defineInRange("enginePower", 1.0, 0.1, 10.0);
        ENGINE_FUEL = b.comment("How much fuel the engines burn: 1 = as usual, 0.5 = half of it, 0 = none, but a little has to be in the tank")
            .defineInRange("engineFuel", 1.0, 0.0, 10.0);
        b.pop();
        b.comment("Generators").push("generators");
        GENERATOR_POWER = b.comment("How much the generators give, and how hard they are to turn: 1 = as usual, 2 = twice as much")
            .defineInRange("generatorPower", 1.0, 0.1, 10.0);
        WIRE_AMPS = b.comment("How many amperes one wire of a coil gives for every block that the coil is long, on the generator that is built from shafts. The volts come from the speed and the magnets")
            .defineInRange("wireAmpsPerBlock", 0.5, 0.01, 100.0);
        b.pop();
        SPEC = b.build();
    }
}
