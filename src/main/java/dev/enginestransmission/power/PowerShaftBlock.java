package dev.enginestransmission.power;

import com.george_vi.electroenergetics.CEEItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * What a shaft of Create becomes with magnets on it, a piece of a rotor. It has no item: without
 * the magnets it is a shaft of Create again. A bare one stands for a shaft of Create in the line of a reducer, where it turns with
 * the mod's own speed, and looks just like it; {@link PowerShaftBlockEntity} turns it back when there is no reducer any more.
 */
public class PowerShaftBlock extends RotatedPillarBlock implements IBE<PowerShaftBlockEntity>, IWrenchable {
    /** The best grade of the magnets on it, 0 = none. {@link PowerShaftBlockEntity#grades} knows each of them. */
    public static final IntegerProperty MAGNET = IntegerProperty.create("magnet", 0, 3);
    /** How many magnets, if there are any. In the first builds of 0.4.0 it was one big one: that one counts as all of them. */
    public static final IntegerProperty MAGNETS = IntegerProperty.create("magnets", 1, GeneratorMath.MOST_MAGNETS);
    /** Only from the first builds of 0.4.0, where wires were wound on one shaft: {@link PowerShaftBlockEntity} gives them back. */
    static final IntegerProperty WIRES = IntegerProperty.create("wires", 0, GeneratorMath.MOST_WIRES);

    public PowerShaftBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(AXIS, Axis.Y).setValue(MAGNET, 0).setValue(MAGNETS, GeneratorMath.MOST_MAGNETS).setValue(WIRES, 0));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MAGNET, MAGNETS, WIRES);
    }

    /** A shaft of Create that lies in the line of a reducer becomes a part of the line. */
    static boolean joinLine(Level level, BlockPos pos, Axis axis) {
        if (!level.isLoaded(pos)) {
            return false;
        }

        BlockState s = level.getBlockState(pos);
        if (!AllBlocks.SHAFT.has(s) || s.getValue(AXIS) != axis || s.getValue(BlockStateProperties.WATERLOGGED)) {
            return false;
        }

        return level.setBlock(pos, ETBlocks.POWER_SHAFT.get().defaultBlockState().setValue(AXIS, axis), 3);
    }

    static BlockState createShaft(BlockState state) {
        return AllBlocks.SHAFT.getDefaultState().setValue(AXIS, state.getValue(AXIS));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return AllBlocks.SHAFT.asStack();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        double r = state.getValue(MAGNET) > 0 ? 6.0 : 3.0;
        double a = 8.0 - r;
        double b = 8.0 + r;
        return switch (state.getValue(AXIS)) {
            case X -> Block.box(0.0, a, a, 16.0, b, b);
            case Y -> Block.box(a, 0.0, a, b, 16.0, b);
            case Z -> Block.box(a, a, 0.0, b, b, 16.0);
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (stack.getItem() instanceof BlockItem corner && corner.getBlock() instanceof TiltedShaftBlock) {
            return atCorner(corner, state.getValue(AXIS), level, pos, player, hand, hit);
        }

        if (AllBlocks.SHAFT.isIn(stack) && stack.getItem() instanceof BlockItem item) {
            // On a bare shaft the next one goes to its end, at the side of a rotor it looks at it with its end, as the shafts of a stator do.
            boolean bare = level.getBlockEntity(pos) instanceof PowerShaftBlockEntity be && be.bare();
            Axis axis = bare ? state.getValue(AXIS) : hit.getDirection().getAxis();
            BlockPos to = pos.relative(hit.getDirection());
            if (bare) {
                double along = hit.getLocation().get(axis) - pos.getCenter().get(axis);
                Direction way = Direction.fromAxisAndDirection(axis, along < 0.0 ? AxisDirection.NEGATIVE : AxisDirection.POSITIVE);
                to = pos.relative(way);

                for (int i = 0; i < LineEnd.LONGEST; i++) {
                    BlockState next = level.getBlockState(to);
                    if (!(next.getBlock() instanceof PowerShaftBlock) || next.getValue(AXIS) != axis) {
                        break;
                    }

                    to = to.relative(way);
                }
            }

            return level.getBlockState(to).canBeReplaced()
                ? PlacementOffset.success(to, s -> s.setValue(AXIS, axis)).placeInWorld(level, item, player, hand, hit)
                : ItemInteractionResult.FAIL;
        }

        return put(stack, state, level, pos, player);
    }

    /** A tilted shaft goes to the corner that is nearest to where the player clicks. */
    private static ItemInteractionResult atCorner(BlockItem item, Axis axis, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Vec3 at = hit.getLocation().subtract(pos.getCenter());
        Vec3i best = null;
        double most = 0.0;

        for (Vec3i to : StatorCoilBlock.around(axis)) {
            double near = at.x * to.getX() + at.y * to.getY() + at.z * to.getZ();
            if (to.distManhattan(Vec3i.ZERO) == 2 && near > most && level.getBlockState(pos.offset(to)).canBeReplaced()) {
                best = to;
                most = near;
            }
        }

        if (best == null) {
            return ItemInteractionResult.FAIL;
        }

        boolean second = StatorCoilBlock.isSecond(axis, best);
        return PlacementOffset.success(pos.offset(best), s -> s.setValue(TiltedShaftBlock.AXIS, axis).setValue(TiltedShaftBlock.SECOND, second))
            .placeInWorld(level, item, player, hand, hit);
    }

    /** Puts one more magnet on a shaft. The state is what the block is, or for a shaft of Create what it is about to become. */
    static ItemInteractionResult put(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        int mk = GeneratorMath.magnet(stack);
        if (mk == 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        int old = state.getValue(MAGNET);
        int magnets = old > 0 ? state.getValue(MAGNETS) : 0;
        boolean full = magnets >= GeneratorMath.MOST_MAGNETS;
        if (level.isClientSide) {
            player.displayClientMessage(
                full
                    ? Component.translatable("create_engines_transmission.power_shaft.all_magnets")
                    : Component.translatable("create_engines_transmission.power_shaft.magnets", magnets + 1, GeneratorMath.MOST_MAGNETS),
                true
            );
        } else if (!full) {
            int[] grades = Arrays.copyOf(old > 0 ? grades(state, level.getBlockEntity(pos)) : new int[0], magnets + 1);
            grades[magnets] = mk;
            level.setBlock(pos, state.setValue(MAGNET, Math.max(old, mk)).setValue(MAGNETS, magnets + 1), 3);
            if (level.getBlockEntity(pos) instanceof PowerShaftBlockEntity be) {
                be.setGrades(grades);
            }

            if (!player.isCreative()) {
                stack.shrink(1);
            }

            level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.8F, 0.9F + 0.05F * magnets);
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The grade of every magnet, also when only the block is known. */
    private static int[] grades(BlockState state, @Nullable BlockEntity be) {
        if (be instanceof PowerShaftBlockEntity s && s.magnets() > 0) {
            return s.grades();
        }

        int[] same = new int[state.getValue(MAGNET) > 0 ? state.getValue(MAGNETS) : 0];
        Arrays.fill(same, state.getValue(MAGNET));
        return same;
    }

    private static List<ItemStack> parts(BlockState state, @Nullable BlockEntity be) {
        List<ItemStack> out = new ArrayList<>();
        int[] grades = grades(state, be);

        for (int mk = 1; mk <= 3; mk++) {
            int grade = mk;
            int count = (int)Arrays.stream(grades).filter(g -> g == grade).count();
            if (count > 0) {
                out.add(GeneratorMath.magnetStack(mk, count));
            }
        }

        int wires = state.getValue(WIRES) + (be instanceof PowerShaftBlockEntity s ? s.oldWires() : 0);
        if (wires > 0) {
            out.add(CEEItems.COPPER_WIRE.asStack(wires));
        }

        return out;
    }

    /** The magnets or the wires come off and a shaft of Create is left. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        List<ItemStack> parts = parts(state, ctx.getLevel().getBlockEntity(ctx.getClickedPos()));
        if (parts.isEmpty()) {
            return IWrenchable.super.onWrenched(state, ctx);
        }

        Level level = ctx.getLevel();
        if (!level.isClientSide) {
            level.setBlock(ctx.getClickedPos(), createShaft(state), 3);
            give(ctx, parts);
            IWrenchable.playRemoveSound(level, ctx.getClickedPos());
        }

        return InteractionResult.SUCCESS;
    }

    static void give(UseOnContext ctx, List<ItemStack> stacks) {
        Player p = ctx.getPlayer();

        for (ItemStack s : stacks) {
            if (p == null) {
                popResource(ctx.getLevel(), ctx.getClickedPos(), s);
            } else if (!p.isCreative()) {
                p.getInventory().placeItemBackInInventory(s);
            }
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = parts(state, params.getOptionalParameter(LootContextParams.BLOCK_ENTITY));
        out.add(AllBlocks.SHAFT.asStack());
        return out;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<PowerShaftBlockEntity> getBlockEntityClass() {
        return PowerShaftBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PowerShaftBlockEntity> getBlockEntityType() {
        return ETBlockEntities.POWER_SHAFT.get();
    }
}
