package dev.enginestransmission.engine;

import com.simibubi.create.AllItems;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.core.Direction.Plane;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import com.mojang.datafixers.util.Pair;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.util.StandingDrops;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class BigCasingBlock extends Block implements IBE<BigCasingBlockEntity>, IWrenchable {
    public static final DirectionProperty FACING = EngineBlock.FACING;
    public static final IntegerProperty GX = IntegerProperty.create("gx", 0, 2);
    public static final IntegerProperty GY = IntegerProperty.create("gy", 0, 2);
    public static final IntegerProperty CELL = EngineBlock.CELL;

    private static final Map<Pair<VoxelShape, VoxelShape>, VoxelShape> SHARED = new ConcurrentHashMap<>();

    public BigCasingBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(GX, 0).setValue(GY, 0).setValue(CELL, 0));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, GX, GY, CELL);
    }

    public BlockState stateFor(Direction facing, int cell, int gx, int gy) {
        return this.defaultBlockState().setValue(FACING, facing).setValue(CELL, cell).setValue(GX, gx).setValue(GY, gy);
    }

    public BlockPos crankPos(BlockState state, BlockPos pos) {
        return BigEngineShapes.across(pos, state.getValue(FACING), 1 - state.getValue(GX), -state.getValue(GY));
    }

    @Nullable
    public EngineBlock crank(BlockGetter level, BlockState state, BlockPos pos) {
        BlockState s = level.getBlockState(this.crankPos(state, pos));
        return s.getBlock() instanceof EngineBlock eb
                && eb.type.big
                && s.getValue(EngineBlock.FACING) == state.getValue(FACING)
                && s.getValue(EngineBlock.CELL) == state.getValue(CELL)
            ? eb
            : null;
    }

    public boolean belongsTo(BlockState state, BlockPos pos, BlockPos front, Direction facing) {
        return state.getValue(FACING) == facing && this.crankPos(state, pos).relative(facing, state.getValue(CELL)).equals(front);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape s = this.engineShape(state, level, pos);
        EngineBlock eb = state.getValue(CELL) == 0 ? this.crank(level, state, pos) : null;
        return eb == null ? s : EngineMounts.with(s, level, this.crankPos(state, pos), eb.type, state.getValue(FACING), state.getValue(GX), state.getValue(GY));
    }

    private VoxelShape engineShape(BlockState state, BlockGetter level, BlockPos pos) {
        EngineBlock eb = this.crank(level, state, pos);
        if (eb == null) {
            return Shapes.block();
        }

        BlockPos crank = this.crankPos(state, pos);
        int turbine = eb.turbine(level, level.getBlockState(crank), crank);
        VoxelShape own = BigEngineShapes.shape(eb.type, state.getValue(FACING), state.getValue(CELL), state.getValue(GX), state.getValue(GY), turbine);
        VoxelShape next = state.getValue(GX) == 1 || eb.type.industrial ? Shapes.empty() : neighbourShape(level, pos, this.crankPos(state, pos));
        return next.isEmpty() ? own : SHARED.computeIfAbsent(Pair.of(own, next), p -> Shapes.or(p.getFirst(), p.getSecond()).optimize());
    }

    /** What an engine right next to this one has in the same block: two of them stand side by side and share the blocks between them. */
    private static VoxelShape neighbourShape(BlockGetter level, BlockPos pos, BlockPos ownCrank) {
        for (Direction d : Plane.HORIZONTAL) {
            for (int gy = 0; gy < 2; gy++) {
                BlockPos q = pos.relative(d).below(gy);
                if (!q.equals(ownCrank) && level.getBlockState(q) instanceof BlockState s && s.getBlock() instanceof EngineBlock eb && eb.type.big && !eb.type.industrial) {
                    Direction facing = s.getValue(EngineBlock.FACING);
                    if (facing.getAxis() != d.getAxis()) {
                        int gx = d.getOpposite() == facing.getCounterClockWise() ? 0 : 2;
                        VoxelShape shape = BigEngineShapes.shape(eb.type, facing, s.getValue(EngineBlock.CELL), gx, gy);
                        if (!shape.isEmpty()) {
                            return shape;
                        }
                    }
                }
            }
        }

        return Shapes.empty();
    }

    /** Whether another engine may have a part of its own in this block: only locomotive diesels leave room at their sides. */
    static boolean canShare(BlockGetter level, BlockState state, BlockPos pos, VoxelShape theirs) {
        return state.getBlock() instanceof BigCasingBlock cb
            && state.getValue(GX) != 1
            && cb.crank(level, state, pos) instanceof EngineBlock eb
            && !eb.type.industrial
            && !Shapes.joinIsNotEmpty(cb.engineShape(state, level, pos), theirs, BooleanOp.AND);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.engineShape(state, level, pos);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    public static boolean isSide(BlockState state) {
        return state.getValue(GX) != 1 && !(state.getBlock() instanceof BigControlCasingBlock);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        return !(ctx instanceof DirectionalPlaceContext)
                && isSide(state)
                && !(this.crank(ctx.getLevel(), state, ctx.getClickedPos()) instanceof EngineBlock eb && eb.type.industrial)
            ? ctx.getItemInHand().getItem() instanceof BlockItem item && !(item instanceof EngineItem) && !ctx.replacingClickedOnBlock()
            : false;
    }

    static void restoreSides(Level level, BlockPos crankPos, BlockState crank) {
        if (!EngineBlock.removingBig && crank.getBlock() instanceof EngineBlock eb && eb.type.big) {
            Direction facing = crank.getValue(EngineBlock.FACING);
            int cell = crank.getValue(EngineBlock.CELL);

            for (int gx = 0; gx <= 2; gx += 2) {
                for (int gy = 0; gy < eb.type.height(); gy++) {
                    if (cell != 0 || gx != 0 || gy != 0) {
                        BlockPos p = BigEngineShapes.across(crankPos, facing, gx - 1, gy);
                        if (level.isLoaded(p) && level.getBlockState(p).canBeReplaced()) {
                            VoxelShape shape = BigEngineShapes.shape(eb.type, facing, cell, gx, gy);
                            if (!shape.isEmpty() && level.isUnobstructed(null, shape.move(p.getX(), p.getY(), p.getZ()))) {
                                level.setBlock(p, ETBlocks.BIG_CASING.get().stateFor(facing, cell, gx, gy), 3);
                                level.invalidateCapabilities(p);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (!AllItems.WRENCH.isIn(stack) && !Wiring.isWireItem(stack)) {
            BlockPos crankPos = this.crankPos(state, pos);
            BlockState crank = level.getBlockState(crankPos);
            return this.crank(level, state, pos) == null
                ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : crank.useItemOn(stack, level, player, hand, hit.withPosition(crankPos));
        } else {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (this.crank(level, state, pos) == null) {
            return InteractionResult.PASS;
        }

        BlockPos crankPos = this.crankPos(state, pos);
        return level.getBlockState(crankPos).useWithoutItem(level, player, hit.withPosition(crankPos));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (this.crank(level, state, pos) == null) {
            return InteractionResult.PASS;
        }

        BlockPos crankPos = this.crankPos(state, pos);
        InteractionResult r = EngineBlock.takeOffMount(level, level.getBlockState(crankPos), crankPos, context);
        return r == InteractionResult.PASS && level.getBlockState(crankPos).getBlock() instanceof EngineBlock eb
            ? eb.removeTurbine(level, level.getBlockState(crankPos), crankPos, context.getPlayer())
            : r;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        EngineBlock eb = this.crank(level, state, pos);
        if (eb == null) {
            if (!level.isClientSide) {
                level.destroyBlock(pos, false);
            }

            return InteractionResult.SUCCESS;
        } else {
            BlockPos crankPos = this.crankPos(state, pos);
            return eb.pickUp(level, level.getBlockState(crankPos), crankPos, context.getPlayer());
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        EngineBlock eb = this.crank(level, state, pos);
        return eb == null ? ItemStack.EMPTY : new ItemStack(eb);
    }

    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return this.getCloneItemStack(level, pos, state);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockPos pos = StandingDrops.pos(this, params);
        EngineBlock eb = pos == null ? null : this.crank(params.getLevel(), state, pos);
        if (eb == null) {
            return List.of();
        }

        BlockPos crankPos = this.crankPos(state, pos);
        return eb.drops(params.getLevel(), params.getLevel().getBlockState(crankPos), crankPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        EngineBlock eb = this.crank(level, state, pos);
        if (!level.isClientSide && !player.isCreative() && eb != null) {
            BlockPos crankPos = this.crankPos(state, pos);

            for (ItemStack s : eb.drops(level, level.getBlockState(crankPos), crankPos)) {
                popResource(level, pos, s);
            }
        }

        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        boolean gone = !newState.is(this);
        IBE.onRemove(state, level, pos, newState);
        if (gone && !level.isClientSide && !EngineBlock.removingBig) {
            if (newState.isAir() || !isSide(state)) {
                if (this.crank(level, state, pos) != null) {
                    level.setBlock(this.crankPos(state, pos), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    @Override
    public Class<BigCasingBlockEntity> getBlockEntityClass() {
        return BigCasingBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BigCasingBlockEntity> getBlockEntityType() {
        return ETBlockEntities.BIG_CASING.get();
    }
}
