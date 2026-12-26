package dev.enginestransmission.trolley;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.registry.ETBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Any block but the first of a curve or of a fitting that is turned by some degrees. Its data says which fitting that is. */
public class LinePartBlock extends Block implements IBE<LinePartBlockEntity>, LineCell {
    private static final int LONELY_TICKS = 20;

    public LinePartBlock(Properties props) {
        super(props);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return LineCell.shape(state, level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return player.mayBuild() ? FittingBlock.alter(level, pos, player, false) : InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return ItemRequirement.NONE;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof LinePartBlockEntity be ? be.drops() : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        Fitting f = Fitting.at(level, pos, state);
        return f == null ? ItemStack.EMPTY : new ItemStack(f.block());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    /** Hangs its contacts. A part that no fitting owns, left behind by some other mod, goes by itself after a while. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        this.hang(level, pos, state);
        if (level.getBlockEntity(pos) instanceof LinePartBlockEntity be && be.stray()) {
            if (be.lonely++ < 5) {
                level.scheduleTick(pos, this, LONELY_TICKS);
            } else {
                level.removeBlock(pos, false);
            }
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        super.neighborChanged(state, level, pos, from, fromPos, moved);
        LineCell.look(state, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        LineCell.removed(state, level, pos, newState, moved);
    }

    @Override
    public Class<LinePartBlockEntity> getBlockEntityClass() {
        return LinePartBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LinePartBlockEntity> getBlockEntityType() {
        return ETBlockEntities.LINE_PART.get();
    }
}
