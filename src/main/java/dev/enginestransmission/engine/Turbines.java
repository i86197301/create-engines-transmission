package dev.enginestransmission.engine;

import dev.enginestransmission.registry.ETItems;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/** The mod's own turbines: Mk. I is one, Mk. II two and Mk. III four. They fit into any engine and make it stronger, but not faster, for a little more fuel. */
public final class Turbines {
    public static final int MOST = 3;
    private static final float[] FACTOR = new float[]{1.0F, 1.125F, 1.25F, 1.5F};
    /** Much less than the power it adds. */
    private static final float[] FUEL = new float[]{1.0F, 1.05F, 1.1F, 1.2F};
    private static Map<String, List<Spot>> places;

    private Turbines() {
    }

    /** 1 to 3, or 0 if this is no turbine. */
    public static int mk(ItemStack stack) {
        for (int mk = 1; mk <= MOST; mk++) {
            if (stack.is(ETItems.TURBINES.get(mk - 1).get())) {
                return mk;
            }
        }

        return 0;
    }

    public static ItemStack stack(int mk) {
        return new ItemStack(ETItems.TURBINES.get(Math.clamp(mk, 1, MOST) - 1).get());
    }

    public static float factor(int mk) {
        return FACTOR[Math.clamp(mk, 0, MOST)];
    }

    public static float fuel(int mk) {
        return FUEL[Math.clamp(mk, 0, MOST)];
    }

    /** By how many per cent a factor makes something more: "12.5", "25", "50". */
    public static String percent(float factor) {
        float p = Math.round((factor - 1.0F) * 1000.0F) / 10.0F;
        return p == Math.round(p) ? String.valueOf(Math.round(p)) : String.format("%.1f", p);
    }

    public static String name(int mk) {
        return "Mk. " + "I".repeat(Math.max(1, mk));
    }

    /** Where the turbines of an engine that looks north stand: 1, 2 or 4 flat fans on its roof. */
    public static List<Spot> spots(EngineType type, int mk) {
        return mk < 1 || mk > MOST ? List.of() : places().getOrDefault(type.id + " " + mk, List.of());
    }

    private static synchronized Map<String, List<Spot>> places() {
        if (places == null) {
            Map<String, List<Spot>> map = new HashMap<>();

            try (InputStream in = Turbines.class.getResourceAsStream("turbine_places.txt")) {
                if (in == null) {
                    throw new IllegalStateException("turbine_places.txt missing");
                }

                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    if (!line.isBlank() && !line.startsWith("#")) {
                        String[] w = line.trim().split(" ");
                        List<Spot> spots = new ArrayList<>();

                        for (int i = 2; i + 5 < w.length; i += 6) {
                            spots.add(
                                new Spot(
                                    Double.parseDouble(w[i]), Double.parseDouble(w[i + 1]), Double.parseDouble(w[i + 2]),
                                    Float.parseFloat(w[i + 3]), Float.parseFloat(w[i + 4]), Float.parseFloat(w[i + 5])
                                )
                            );
                        }

                        map.put(w[0] + " " + w[1], List.copyOf(spots));
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException("cannot read turbine_places.txt", e);
            }

            places = map;
        }

        return places;
    }

    /** Pixels: the middle of a fan with the roof under it, z from the front of the engine, half of its width, its height and how deep its foot goes below the roof. */
    public record Spot(double x, double y, double z, float radius, float height, float foot) {
        /** What it takes, x1 y1 z1 x2 y2 z2. */
        public double[] box() {
            double r = this.radius;
            return new double[]{this.x - r, this.y - this.foot, this.z - r, this.x + r, this.y + this.height, this.z + r};
        }
    }
}
