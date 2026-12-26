package dev.enginestransmission.trolley;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Clicked onto the side of a pole, a support hangs in the air as far from it as the player has set, up to the longest arm. */
public class SupportItem extends FittingItem {
    public static final int USUAL = 3;
    /** How far from the pole a player wants supports. Each side keeps its own players here. */
    private static final Map<Player, Integer> OUT = Collections.synchronizedMap(new WeakHashMap<>());

    public SupportItem(Block block, Properties props) {
        super(block, props);
    }

    public static void set(Player player, int blocks) {
        OUT.put(player, Math.clamp(blocks, 1, LineAnchor.REACH));
    }

    @Override
    public BlockPlaceContext spot(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace();
        Level level = ctx.getLevel();
        BlockPos pole = ctx.getClickedPos().relative(d.getOpposite());
        if (!ctx.replacingClickedOnBlock() && d.getAxis().isHorizontal() && LineAnchor.pole(level.getBlockState(pole)) > 0.0) {
            for (int i = ctx.getPlayer() == null ? USUAL : OUT.getOrDefault(ctx.getPlayer(), USUAL); i > 0; i--) {
                BlockPos p = pole.relative(d, i);
                if (level.getBlockState(p).canBeReplaced()) {
                    return BlockPlaceContext.at(ctx, p, d);
                }
            }
        }

        return ctx;
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        return super.place(this.spot(ctx));
    }
}
