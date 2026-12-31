package dev.enginestransmission.engine;

import dev.enginestransmission.ETConfig;
import dev.enginestransmission.fuel.Fuels;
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
import org.jetbrains.annotations.Nullable;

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
        Placing placing = null;

        for (Spot spot : this.spots(ctx)) {
            placing = this.fit(ctx, spot);
            if (placing != null) {
                break;
            }
        }

        if (placing == null) {
            if (player != null && level.isClientSide) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.engine.no_room"), true);
            }

            return InteractionResult.FAIL;
        }

        BlockPos front = placing.spot.front;
        Direction facing = placing.spot.facing;
        if (!level.isClientSide) {
            for (int k = 0; k < placing.positions.size(); k++) {
                level.setBlock(placing.positions.get(k), placing.states.get(k), 3);
            }

            for (BlockPos p : placing.positions) {
                level.invalidateCapabilities(p);
            }

            for (int i : new int[]{0, this.engine.type.length() - 1}) {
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

    /** Where the engine may go, the best place first. */
    private List<Spot> spots(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        int n = this.engine.type.length();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockPos at = ctx.getClickedPos();
        Direction face = ctx.getClickedFace();
        BlockPos clicked = at.relative(face.getOpposite());
        List<Spot> out = new ArrayList<>();
        if (!ctx.replacingClickedOnBlock()) {
            BlockState other = level.getBlockState(clicked);
            if (other.getBlock() instanceof EngineBlock eb && eb.isShaftEnd(other, face)) {
                // The end of a shaft: the two become one.
                Direction same = other.getValue(EngineBlock.FACING);
                out.add(new Spot(face == same ? at.relative(same, n - 1) : at, same));
                return out;
            }

            BlockPos crankPos = clicked;
            BlockState crank = other;
            if (other.getBlock() instanceof BigCasingBlock cb && cb.crank(level, other, clicked) != null) {
                crankPos = cb.crankPos(other, clicked);
                crank = level.getBlockState(crankPos);
            }

            if (this.engine.type.big && crank.getBlock() instanceof EngineBlock eb && eb.type.big && face.getAxis().isHorizontal()) {
                Direction same = crank.getValue(EngineBlock.FACING);
                BlockPos front = EngineBlock.frontPos(crank, crankPos);
                if (face == same) {
                    out.add(new Spot(front.relative(same, n), same));
                } else if (face == same.getOpposite()) {
                    out.add(new Spot(front.relative(face, eb.type.length()), same));
                } else {
                    // The side: in a row with that engine, as close as the two fit.
                    out.add(new Spot(front.relative(face, 2), same));
                    out.add(new Spot(front.relative(face, 3), same));
                }
            }
        }

        out.add(new Spot(at, facing));
        if (this.engine.type.big) {
            // It is three blocks wide: when the block that was aimed at is too near to something, move over a little.
            Direction side = facing.getClockWise();
            int[] over = side == face.getOpposite() ? new int[]{0, -1, 1} : new int[]{0, 1, -1};

            for (int k = 0; k < n; k++) {
                for (int s : over) {
                    if (k != 0 || s != 0) {
                        out.add(new Spot(at.relative(facing, k).relative(side, s), facing));
                    }
                }
            }
        }

        return out;
    }

    /** What to put where, or null if there is no room. */
    @Nullable
    private Placing fit(BlockPlaceContext ctx, Spot spot) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        EngineType type = this.engine.type;
        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();

        for (int i = 0; i < type.length(); i++) {
            positions.add(EngineBlock.cellPos(spot.front, spot.facing, i));
            states.add(this.stateFor(spot.facing, i));
        }

        if (type.big) {
            for (int i = 0; i < type.length(); i++) {
                for (int gy = 0; gy < type.height(); gy++) {
                    for (int gx = 0; gx < 3; gx++) {
                        if ((gx != 1 || gy != 0) && !BigEngineShapes.shape(type, spot.facing, i, gx, gy).isEmpty()) {
                            boolean control = i == 0 && (gx == 0 && gy == 0 || gx == 1 && gy == 1);
                            positions.add(BigEngineShapes.partPos(spot.front, spot.facing, i, gx, gy));
                            states.add((control ? ETBlocks.BIG_CONTROL_CASING.get() : ETBlocks.BIG_CASING.get()).stateFor(spot.facing, i, gx, gy));
                        }
                    }
                }
            }
        }

        Placing out = new Placing(spot, new ArrayList<>(), new ArrayList<>());

        for (int k = 0; k < positions.size(); k++) {
            BlockPos p = positions.get(k);
            BlockState state = states.get(k);
            if (!level.isInWorldBounds(p) || !level.isLoaded(p)) {
                return null;
            }

            BlockState here = level.getBlockState(p);
            boolean replaceable = p.equals(ctx.getClickedPos()) ? ctx.canPlace() : here.canBeReplaced();
            boolean put = true;
            if (type.big) {
                VoxelShape shape = this.bigShape(state);
                if (!level.isUnobstructed(null, shape.move(p.getX(), p.getY(), p.getZ()))) {
                    return null;
                }

                if (!replaceable) {
                    // The side of the engine next to it takes only a part of this block, so both get in.
                    boolean control = state.getBlock() instanceof BigControlCasingBlock;
                    boolean theirs = here.getBlock() instanceof BigControlCasingBlock;
                    if (type.industrial
                        || !(state.getBlock() instanceof BigCasingBlock)
                        || state.getValue(BigCasingBlock.GX) == 1
                        || control && theirs
                        || !BigCasingBlock.canShare(level, here, p, shape)) {
                        return null;
                    }

                    put = control;
                }
            } else if (!replaceable || !level.isUnobstructed(state, p, player == null ? CollisionContext.empty() : CollisionContext.of(player))) {
                return null;
            }

            if (put) {
                out.positions.add(p);
                out.states.add(state);
            }
        }

        return out;
    }

    private record Spot(BlockPos front, Direction facing) {
    }

    private record Placing(Spot spot, List<BlockPos> positions, List<BlockState> states) {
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
                    t.industrial
                        ? "create_engines_transmission.engine.tooltip.size_industrial"
                        : t.big ? "create_engines_transmission.engine.tooltip.size_big" : "create_engines_transmission.engine.tooltip.size", t.length()
                )
                .withStyle(ChatFormatting.GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.tank", t.tankCapacity()).withStyle(ChatFormatting.GRAY));
        if (!Fuels.any()) {
            tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.no_fuel_mod").withStyle(ChatFormatting.RED));
        }

        tooltip.add(
            Component.translatable("create_engines_transmission.engine.tooltip.power", Math.round(8192.0F * t.powerScale() * (float)ETConfig.value(ETConfig.ENGINE_POWER)))
                .withStyle(ChatFormatting.DARK_GRAY)
        );
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.couple").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.rpm", t.maxRpm()).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.turbo").withStyle(ChatFormatting.DARK_GRAY));
        if (t.big) {
            tooltip.add(
                Component.translatable("create_engines_transmission.engine.tooltip." + (t.industrial ? "industrial" : "big")).withStyle(ChatFormatting.DARK_GRAY)
            );
        }

        tooltip.add(Component.translatable("create_engines_transmission.engine.tooltip.starter").withStyle(ChatFormatting.DARK_GRAY));
    }
}
