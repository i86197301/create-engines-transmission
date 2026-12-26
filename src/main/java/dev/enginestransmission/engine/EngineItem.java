package dev.enginestransmission.engine;

import dev.enginestransmission.ETConfig;
import dev.enginestransmission.registry.ETBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class EngineItem extends BlockItem {
    private final EngineBlock engine;

    public EngineItem(EngineBlock block, Properties props) {
        super(block, props);
        this.engine = block;
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        int n = this.engine.type.length();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos front = ctx.getClickedPos();
        BlockPos clicked = ctx.getClickedPos().relative(ctx.getClickedFace().getOpposite());
        BlockState other = level.getBlockState(clicked);
        if (!ctx.replacingClickedOnBlock() && other.getBlock() instanceof EngineBlock eb && eb.isShaftEnd(other, ctx.getClickedFace())) {
            facing = other.getValue(EngineBlock.FACING);
            front = ctx.getClickedFace() == facing ? ctx.getClickedPos().relative(facing, n - 1) : ctx.getClickedPos();
        }

        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            positions.add(EngineBlock.cellPos(front, facing, i));
            states.add(this.stateFor(facing, i));
        }

        if (this.engine.type.big) {
            for (int i = 0; i < n; i++) {
                for (int gy = 0; gy < 2; gy++) {
                    for (int gx = 0; gx < 3; gx++) {
                        if ((gx != 1 || gy != 0) && !BigEngineShapes.shape(this.engine.type, facing, i, gx, gy).isEmpty()) {
                            BlockState cs = (i != 0 || (gx != 0 || gy != 0) && (gx != 1 || gy != 1)
                                    ? ETBlocks.BIG_CASING.get()
                                    : ETBlocks.BIG_CONTROL_CASING.get())
                                .stateFor(facing, i, gx, gy);
                            positions.add(BigEngineShapes.partPos(front, facing, i, gx, gy));
                            states.add(cs);
                        }
                    }
                }
            }
        }

        for (int k = 0; k < positions.size(); k++) {
            BlockPos p = positions.get(k);
            BlockState here = level.getBlockState(p);
            boolean replaceable = p.equals(ctx.getClickedPos()) ? ctx.canPlace() : here.canBeReplaced();
            boolean free = this.engine.type.big
                ? level.isUnobstructed(null, this.bigShape(states.get(k)).move(p.getX(), p.getY(), p.getZ()))
                : level.isUnobstructed(states.get(k), p, player == null ? CollisionContext.empty() : CollisionContext.of(player));
            if (!replaceable || !level.isInWorldBounds(p) || !free) {
                if (player != null && level.isClientSide) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.engine.no_room"), true);
                }

                return InteractionResult.FAIL;
            }
        }

        if (!level.isClientSide) {
            for (int k = 0; k < positions.size(); k++) {
                level.setBlock(positions.get(k), states.get(k), 3);
            }

            for (BlockPos p : positions) {
                level.invalidateCapabilities(p);
            }

            for (int i : new int[]{0, n - 1}) {
                BlockPos p = EngineBlock.cellPos(front, facing, i);
                BlockState s = level.getBlockState(p);
                BlockState joined = this.engine.withJoins(s, level, p);
                if (joined != s) {
                    level.setBlock(p, joined, 3);
                }
            }

            SoundType sound = this.engine.defaultBlockState().getSoundType();
            level.playSound((Player)null, front, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            level.gameEvent(player, GameEvent.BLOCK_PLACE, front);
        }

        ItemStack stack = ctx.getItemInHand();
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private VoxelShape bigShape(BlockState s) {
        return s.getBlock() instanceof EngineBlock
            ? BigEngineShapes.shape(this.engine.type, s.getValue(EngineBlock.FACING), s.getValue(EngineBlock.CELL), 1, 0)
            : BigEngineShapes.shape(
                this.engine.type,
                s.getValue(BigCasingBlock.FACING),
                s.getValue(BigCasingBlock.CELL),
                s.getValue(BigCasingBlock.GX),
                s.getValue(BigCasingBlock.GY)
            );
    }

    private BlockState stateFor(Direction facing, int cell) {
        return this.engine.defaultBlockState().setValue(EngineBlock.FACING, facing).setValue(EngineBlock.CELL, cell);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        EngineType t = this.engine.type;
        tooltip.add(
            Component.translatable(
                    "create_engines_transmission.engine.tooltip.layout",
                    Component.translatable("create_engines_transmission.layout." + Character.toLowerCase(t.layout)),
                    t.cylinders
                )
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(
            Component.translatable(
                    t.big ? "create_engines_transmission.engine.tooltip.size_big" : "create_engines_transmission.engine.tooltip.size", t.length()
                )
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.tank", t.tankCapacity()).withStyle(ChatFormatting.GRAY));
        tooltip.add(
            Component.translatable("create_engines_transmission.engine.tooltip.power", Math.round(8192.0F * t.powerScale() * (float)ETConfig.value(ETConfig.ENGINE_POWER)))
                .withStyle(ChatFormatting.DARK_GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.couple").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(
            Component.translatable(t.big ? "create_engines_transmission.engine.tooltip.big" : "create_engines_transmission.engine.tooltip.turbo")
                .withStyle(ChatFormatting.DARK_GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.starter").withStyle(ChatFormatting.DARK_GRAY));
    }
}
