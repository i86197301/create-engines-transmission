package dev.enginestransmission.compat.offroad;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.index.OffroadDataComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wheel mount with a wheel on both sides. The shaft goes through it across the wheels' axle, as a vehicle's drive shaft does. */
public class DoubleMountBlock extends WheelMountBlock {
    public DoubleMountBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends WheelMountBlockEntity> getBlockEntityType() {
        return DoubleMounts.TYPE.get();
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side.getAxis() == this.getRotationAxis(state);
    }

    /** By the shafts beside it; without them, or sneaking, one wheel towards the player or both aside. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        Direction shaft = sneaking ? null : this.getPreferredHorizontalFacing(context);
        Direction look = context.getHorizontalDirection();
        return this.defaultBlockState().setValue(HORIZONTAL_FACING, shaft != null || sneaking ? (shaft != null ? shaft : look).getClockWise() : look.getOpposite());
    }

    /** A tyre or an empty hand on a wheel's side changes the tyre there; from below it is the nearer wheel. */
    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        Direction side = hit.getDirection();
        if (side == Direction.DOWN) {
            Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos));
            side = at.x * facing.getStepX() + at.z * facing.getStepZ() >= 0.0 ? facing : facing.getOpposite();
        }

        boolean tyre = held.has(OffroadDataComponents.TIRE);
        if (side.getAxis() != facing.getAxis() || !tyre && !held.isEmpty() || !(level.getBlockEntity(pos) instanceof DoubleMountBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        WheelMountBlockEntity wheel = be.wheel(side);
        ItemStack old = wheel.getHeldItem();
        if (!tyre && old.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!level.isClientSide) {
            wheel.getInventory().setItem(0, held.copyWithCount(1));
            if (tyre && !player.hasInfiniteMaterials()) {
                held.shrink(1);
            }

            player.getInventory().placeItemBackInInventory(old);
            level.playSound(
                null, pos, tyre ? SoundEvents.ITEM_FRAME_ADD_ITEM : SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.75F, 0.8F + level.random.nextFloat() * 0.4F
            );
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this) && level.getBlockEntity(pos) instanceof DoubleMountBlockEntity be) {
            BlockPos at = pos.relative(state.getValue(HORIZONTAL_FACING).getOpposite());
            Containers.dropItemStack(level, at.getX(), at.getY(), at.getZ(), be.far().getHeldItem());
        }

        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, Builder params) {
        return List.of(new ItemStack(this));
    }

    /** Only the mount: the block entity adds the tyres. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return new ItemRequirement(ItemUseType.CONSUME, new ItemStack(this));
    }
}
