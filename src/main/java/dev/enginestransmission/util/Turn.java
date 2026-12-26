package dev.enginestransmission.util;

import net.minecraft.world.phys.Vec3;

/** Turns places on a block together with the block. */
public final class Turn {
    private Turn() {
    }

    /** A place in 1/16 of a block, turned so many quarters clockwise seen from above, in blocks. */
    public static Vec3 place(double x, double y, double z, int quarters) {
        for (int i = Math.floorMod(quarters, 4); i > 0; i--) {
            double nx = 16.0 - z;
            z = x;
            x = nx;
        }

        return new Vec3(x / 16.0, y / 16.0, z / 16.0);
    }
}
