package dev.enginestransmission.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class StandingDrops {
    private StandingDrops() {
    }

    @Nullable
    public static BlockPos pos(Block block, Builder params) {
        Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null) {
            return null;
        }

        BlockPos pos = BlockPos.containing(origin);
        return params.getLevel().getBlockState(pos).is(block) ? pos : null;
    }
}
