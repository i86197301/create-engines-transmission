package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.content.pole.ConcretePoleBlock;
import com.simibubi.create.content.decoration.girder.GirderBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What holds a support of the overhead line: the nearest pole, or else a wall beside the line, or else the ceiling. The arm ends at this point,
 * counted from the corner of the support's block; high: the arm runs above that block and not inside it.
 */
public record LineAnchor(LineAnchor.Kind kind, Vec3 to, boolean high) {
    /** How far from the line a pole or a wall may be, blocks. */
    public static final int REACH = 6;
    private static final int CEILING = 4;
    /** The height of the arm, blocks. A low one goes on from the beam that carries the insulators. */
    public static final double HIGH = 1.25;
    public static final double LOW = 0.934;
    private static final List<Vec3i> AROUND = around();

    private static List<Vec3i> around() {
        List<Vec3i> out = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                if ((x != 0 || z != 0) && x * x + z * z <= REACH * REACH) {
                    out.add(new Vec3i(x, 0, z));
                }
            }
        }

        out.sort(Comparator.comparingInt(v -> v.getX() * v.getX() + v.getZ() * v.getZ()));
        return List.copyOf(out);
    }

    /** Half the width of a pole, blocks; 0 = this is no pole. */
    public static double pole(BlockState s) {
        if (s.getBlock() instanceof FenceBlock) {
            return 0.125;
        } else {
            return s.getBlock() instanceof GirderBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof ConcretePoleBlock ? 0.25 : 0.0;
        }
    }

    /** Whereto the nearest pole is; null = there is none. */
    @Nullable
    static Vec3i nearestPole(Level level, BlockPos pos) {
        for (Vec3i v : AROUND) {
            if (pole(level.getBlockState(pos.offset(v))) > 0.0 || pole(level.getBlockState(pos.offset(v).above())) > 0.0) {
                return v;
            }
        }

        return null;
    }

    /** angle: the way the line runs past the support, degrees clockwise from the north. */
    @Nullable
    public static LineAnchor find(Level level, BlockPos pos, double angle) {
        Vec3i v = nearestPole(level, pos);
        if (v != null) {
            double above = pole(level.getBlockState(pos.offset(v).above()));
            Vec3 way = Vec3.atLowerCornerOf(v);
            double half = above > 0.0 ? above : pole(level.getBlockState(pos.offset(v)));
            return at(LineAnchor.Kind.POLE, way.scale(1.0 - half / way.length()), above > 0.0);
        }

        double a = Math.toRadians(angle);
        for (int i = 1; i <= REACH; i++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (Math.abs(d.getStepX() * Math.sin(a) - d.getStepZ() * Math.cos(a)) < 0.8) {
                    for (int up = 1; up >= 0; up--) {
                        BlockPos p = pos.relative(d, i).above(up);
                        if (level.getBlockState(p).isFaceSturdy(level, p, d.getOpposite())) {
                            return at(LineAnchor.Kind.WALL, Vec3.atLowerCornerOf(d.getNormal()).scale(i - 0.5), up == 1);
                        }
                    }
                }
            }
        }

        for (int i = 1; i <= CEILING; i++) {
            BlockPos p = pos.above(i);
            if (level.getBlockState(p).isFaceSturdy(level, p, Direction.DOWN)) {
                return new LineAnchor(LineAnchor.Kind.CEILING, new Vec3(0.5, i, 0.5), true);
            }
        }

        return null;
    }

    private static LineAnchor at(LineAnchor.Kind kind, Vec3 way, boolean high) {
        return new LineAnchor(kind, way.add(0.5, high ? HIGH : LOW, 0.5), high);
    }

    /** How long the arm is, blocks. */
    public double length() {
        return this.kind == LineAnchor.Kind.CEILING ? this.to.y - LOW : Math.hypot(this.to.x - 0.5, this.to.z - 0.5);
    }

    public enum Kind {
        POLE,
        WALL,
        CEILING;

        public String key() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
