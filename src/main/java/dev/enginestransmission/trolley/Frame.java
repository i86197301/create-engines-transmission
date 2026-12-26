package dev.enginestransmission.trolley;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record Frame(BlockPos pos, int turns, @Nullable Pose3dc pose) {
    public static int turns(Direction facing) {
        return (facing.get2DDataValue() + 2) % 4;
    }

    public Vec3 block(Vec3 v) {
        double x = v.x;
        double z = v.z;

        for (int i = 0; i < this.turns; i++) {
            double nx = 1.0 - z;
            z = x;
            x = nx;
        }

        return new Vec3(x, v.y, z);
    }

    public Vec3 unblock(Vec3 v) {
        double x = v.x;
        double z = v.z;

        for (int i = 0; i < this.turns; i++) {
            double nx = z;
            z = 1.0 - x;
            x = nx;
        }

        return new Vec3(x, v.y, z);
    }

    public Vec3 world(Vec3 own) {
        Vec3 p = this.block(own).add(this.pos.getX(), this.pos.getY(), this.pos.getZ());
        return this.pose == null ? p : this.pose.transformPosition(p);
    }

    public Vec3 own(Vec3 world) {
        Vec3 p = this.pose == null ? world : this.pose.transformPositionInverse(world);
        return this.unblock(p.subtract(this.pos.getX(), this.pos.getY(), this.pos.getZ()));
    }

    public Vec3 ownDirection(Vec3 dir) {
        Vec3 d = this.pose == null ? dir : this.pose.transformNormalInverse(dir);
        return this.unblock(d).subtract(this.unblock(Vec3.ZERO));
    }

    public static Vec3i turn(Vec3i v, int turns) {
        int x = v.getX();
        int z = v.getZ();

        for (int i = 0; i < turns; i++) {
            int nx = -z;
            z = x;
            x = nx;
        }

        return new Vec3i(x, v.getY(), z);
    }
}
