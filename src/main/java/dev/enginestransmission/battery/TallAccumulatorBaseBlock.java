package dev.enginestransmission.battery;

import dev.enginestransmission.util.StandingDrops;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TallAccumulatorBaseBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public TallAccumulatorBaseBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    public static BlockPos headPos(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING));
    }

    private static BlockState head(BlockGetter level, BlockPos pos, BlockState state) {
        BlockState h = level.getBlockState(headPos(pos, state));
        return h.getBlock() instanceof BigAccumulatorBlock b && b.tall && h.getValue(BigAccumulatorBlock.FACING) == state.getValue(FACING) ? h : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockState h = head(level, pos, state);
        return h == null ? Shapes.block() : BigAccumulatorBlock.cellShape(h);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockPos pos = StandingDrops.pos(this, params);
        BlockState h = pos == null ? null : head(params.getLevel(), pos, state);
        return h == null ? List.of() : getDrops(h, params.getLevel(), headPos(pos, state), params.getLevel().getBlockEntity(headPos(pos, state)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockState h = head(level, pos, state);
        if (h != null && !level.isClientSide) {
            level.destroyBlock(headPos(pos, state), !player.isCreative(), player);
        }

        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this) && head(level, pos, state) != null) {
            level.setBlock(headPos(pos, state), Blocks.AIR.defaultBlockState(), 3);
        }

        super.onRemove(state, level, pos, newState, moved);
    }

    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        BlockState h = head(level, pos, state);
        return h == null ? ItemStack.EMPTY : new ItemStack(h.getBlock());
    }
}
