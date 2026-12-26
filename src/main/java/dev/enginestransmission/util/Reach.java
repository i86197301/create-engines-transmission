package dev.enginestransmission.util;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class Reach {
    private Reach() {
    }

    public static double sqr(Player player, BlockPos pos) {
        return SableCompanion.INSTANCE.distanceSquaredWithSubLevels(player.level(), player.position(), pos.getCenter());
    }

    public static Vec3 eye(Player player, BlockPos pos) {
        SubLevelAccess body = SableCompanion.INSTANCE.getContaining(player.level(), pos);
        return body == null ? player.getEyePosition() : body.logicalPose().transformPositionInverse(player.getEyePosition());
    }
}
