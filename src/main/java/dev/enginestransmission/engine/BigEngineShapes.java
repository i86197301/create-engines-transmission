package dev.enginestransmission.engine;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BigEngineShapes {
    public static final int CRANK_GX = 1;
    public static final int STARTER_GX = 0;
    public static final int STARTER_GY = 0;
    public static final int GOVERNOR_GX = 1;
    public static final int GOVERNOR_GY = 1;
    private static Map<String, List<float[]>[]> data;
    private static final Map<String, VoxelShape> CACHE = new ConcurrentHashMap<>();

    private BigEngineShapes() {
    }

    private static synchronized Map<String, List<float[]>[]> data() {
        if (data != null) {
            return data;
        }

        Map<String, List<float[]>[]> map = new HashMap<>();

        try (InputStream in = BigEngineShapes.class.getResourceAsStream("big_engine_shapes.txt")) {
            if (in == null) {
                throw new IllegalStateException("big_engine_shapes.txt missing");
            }

            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));

            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    String[] t = line.trim().split(" ");
                    EngineType type = EngineType.byId(t[0]);
                    if (type != null) {
                        List<float[]>[] arr = map.computeIfAbsent(t[0], k -> new List[type.length() * 9]);
                        int idx = Integer.parseInt(t[1]) * 9 + Integer.parseInt(t[3]) * 3 + Integer.parseInt(t[2]);
                        if (arr[idx] == null) {
                            arr[idx] = new ArrayList<>();
                        }

                        float[] b = new float[6];

                        for (int i = 0; i < 6; i++) {
                            b[i] = Float.parseFloat(t[4 + i]);
                        }

                        arr[idx].add(b);
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("cannot read big_engine_shapes.txt", e);
        }

        data = map;
        return map;
    }

    public static VoxelShape shape(EngineType type, Direction facing, int cell, int gx, int gy) {
        String key = type.id + " " + facing.get2DDataValue() + " " + cell + " " + gx + " " + gy;
        return CACHE.computeIfAbsent(key, k -> {
            List<float[]>[] arr = data().get(type.id);
            int idx = cell * 9 + gy * 3 + gx;
            if (arr != null && idx < arr.length && arr[idx] != null) {
                VoxelShape s = Shapes.empty();

                for (float[] b : arr[idx]) {
                    s = Shapes.or(s, EngineBlock.rotatedBox(b, facing));
                }

                return s.optimize();
            } else {
                return Shapes.empty();
            }
        });
    }

    /** The same with the turbines that stand in this part of the engine. */
    static VoxelShape shape(EngineType type, Direction facing, int cell, int gx, int gy, int turbine) {
        VoxelShape own = shape(type, facing, cell, gx, gy);
        if (turbine == 0) {
            return own;
        }

        return CACHE.computeIfAbsent(type.id + " " + facing.get2DDataValue() + " " + cell + " " + gx + " " + gy + " " + turbine, k ->
            withTurbines(own, type, facing, turbine, new double[]{gx * 16 - 16, gy * 16, cell * 16}, new double[]{16.0, 16.0, 16.0}));
    }

    /** What the turbines take in a part of the engine that begins at from and is as big as size, added to a shape. The numbers in the shape count from its block. */
    static VoxelShape withTurbines(VoxelShape own, EngineType type, Direction facing, int turbine, double[] from, double[] size) {
        VoxelShape s = own;
        // A small engine sticks out of its own block, so its part begins before it.
        double[] block = new double[]{Math.floor(from[0] / 16.0) * 16.0 + (size[0] > 16.0 ? 16.0 : 0.0), from[1], from[2]};

        for (Turbines.Spot spot : Turbines.spots(type, turbine)) {
            double[] b = spot.box();
            float[] in = new float[6];
            boolean here = true;

            for (int i = 0; i < 3; i++) {
                double lo = Math.max(from[i], b[i]);
                double hi = Math.min(from[i] + size[i], b[i + 3]);
                here &= lo < hi;
                in[i] = (float)(lo - block[i]);
                in[i + 3] = (float)(hi - block[i]);
            }

            if (here) {
                s = Shapes.or(s, EngineBlock.rotatedBox(in, facing));
            }
        }

        return s.optimize();
    }

    public static BlockPos across(BlockPos pos, Direction facing, int side, int up) {
        return pos.relative(facing.getCounterClockWise(), -side).above(up);
    }

    public static BlockPos partPos(BlockPos front, Direction facing, int cell, int gx, int gy) {
        return across(EngineBlock.cellPos(front, facing, cell), facing, gx - 1, gy);
    }

    public static List<BlockPos> allParts(BlockPos front, Direction facing, EngineType type) {
        List<BlockPos> out = new ArrayList<>();

        for (int c = 0; c < type.length(); c++) {
            for (int gy = 0; gy < type.height(); gy++) {
                for (int gx = 0; gx < 3; gx++) {
                    out.add(partPos(front, facing, c, gx, gy));
                }
            }
        }

        return out;
    }
}
