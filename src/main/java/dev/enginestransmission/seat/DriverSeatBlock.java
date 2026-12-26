package dev.enginestransmission.seat;

import com.simibubi.create.AllItems;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatInteractionBehaviour;
import com.simibubi.create.content.contraptions.actors.seat.SeatMovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.DoorMovingInteraction;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorMovementBehaviour;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.desk.ReverserItem;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.util.Reach;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.jetbrains.annotations.Nullable;

public class DriverSeatBlock extends SeatBlock implements IWrenchable, IBE<DriverSeatBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    /** Whether a reverser stands on the console at the driver's right. */
    public static final BooleanProperty REVERSER = BooleanProperty.create("reverser");
    /** Middle of the reverser's plate, 1/16 of a block, on a seat that faces north. */
    public static final Vec3 REVERSER_AT = new Vec3(13.7, 10.6, 4.6);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> WITH_REVERSER = new EnumMap<>(Direction.class);
    public DriverSeatBlock(Properties properties) {
        super(properties, DyeColor.GRAY);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(COLOR, DyeColor.GRAY).setValue(REVERSER, false));
    }

    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            MovementBehaviour.REGISTRY.register(ETBlocks.DRIVER_SEAT.get(), new SeatMovementBehaviour());
            MovingInteractionBehaviour.REGISTRY.register(ETBlocks.DRIVER_SEAT.get(), new SeatInteractionBehaviour());
            MovementBehaviour.REGISTRY.register(ETBlocks.TROLLEY_DOOR.get(), new SlidingDoorMovementBehaviour());
            MovingInteractionBehaviour.REGISTRY.register(ETBlocks.TROLLEY_DOOR.get(), new DoorMovingInteraction());
        });
    }

    private static VoxelShape turned(Direction d, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (d) {
            case EAST -> Block.box(16.0 - z2, y1, x1, 16.0 - z1, y2, x2);
            case SOUTH -> Block.box(16.0 - x2, y1, 16.0 - z2, 16.0 - x1, y2, 16.0 - z1);
            case WEST -> Block.box(z1, y1, 16.0 - x2, z2, y2, 16.0 - x1);
            default -> Block.box(x1, y1, z1, x2, y2, z2);
        };
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, COLOR, REVERSER));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(REVERSER) ? WITH_REVERSER : SHAPES).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (stack.getItem() instanceof ReverserItem) {
            return putReverser(stack, state, level, pos, player);
        }

        if (level.getBlockEntity(pos) instanceof DriverSeatBlockEntity seat && state.getValue(REVERSER)) {
            if (seat.reverser.insert(level, pos, stack)) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }

            if (onReverser(state, pos, hit.getLocation())) {
                if (AllItems.WRENCH.isIn(stack)) {
                    return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
                }

                if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) {
                    seat.reverser.click(level, pos, player, step(state, pos, player, hit.getLocation()), player.isShiftKeyDown());
                }

                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        DyeColor dye = DyeColor.getColor(stack);
        if (dye != null && dye != this.getColor()) {
            return dye == state.getValue(COLOR) ? super.useItemOn(ItemStack.EMPTY, state, level, pos, player, hand, hit) : paint(state, level, pos, dye);
        } else {
            return dye != null && dye != state.getValue(COLOR) ? paint(state, level, pos, dye) : super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
    }

    private static ItemInteractionResult putReverser(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (state.getValue(REVERSER)) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.driver_seat.has_reverser"), true);
            }

            return ItemInteractionResult.CONSUME;
        }

        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(REVERSER, true));
            if (level.getBlockEntity(pos) instanceof DriverSeatBlockEntity seat) {
                seat.reverser.install(LockItem.keyOut(stack));
                seat.sendData();
            }

            if (!player.isCreative()) {
                stack.shrink(1);
            }

            level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** From the block to the seat that faces north, 1/16 of a block. */
    private static Vec3 own(BlockState state, BlockPos pos, Vec3 at) {
        double x = at.x - pos.getX();
        double z = at.z - pos.getZ();

        for (int i = (state.getValue(FACING).get2DDataValue() + 2) % 4; i > 0; i--) {
            double nz = 1.0 - x;
            x = z;
            z = nz;
        }

        return new Vec3(x * 16.0, (at.y - pos.getY()) * 16.0, z * 16.0);
    }

    /** Whether a place on the seat is the reverser and not the seat itself. */
    public static boolean onReverser(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 p = own(state, pos, hit);
        return state.getValue(REVERSER)
            && p.y > REVERSER_AT.y - 1.5
            && p.y < REVERSER_AT.y + 3.0
            && Math.abs(p.x - REVERSER_AT.x) < 2.4
            && Math.abs(p.z - REVERSER_AT.z) < 2.6;
    }

    /** A click ahead of the middle moves the handle one place forward, a click behind it one place back. */
    private static int step(BlockState state, BlockPos pos, Player player, Vec3 hit) {
        Vec3 p = own(state, pos, hit);
        Vec3 eye = own(state, pos, Reach.eye(player, pos));
        double down = eye.y - p.y;
        double z = down < 0.1 ? p.z : p.z + (p.z - eye.z) * (p.y - REVERSER_AT.y) / down;
        return z < REVERSER_AT.z ? 1 : -1;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!onReverser(state, pos, ctx.getClickLocation())) {
            return IWrenchable.super.onWrenched(state, ctx);
        }

        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DriverSeatBlockEntity seat) {
            ItemStack off = seat.reverser.item();
            level.setBlockAndUpdate(pos, state.setValue(REVERSER, false));
            level.removeBlockEntity(pos);
            Player p = ctx.getPlayer();
            if (p == null) {
                popResource(level, pos, off);
            } else if (!p.isCreative()) {
                p.getInventory().placeItemBackInInventory(off);
            }

            IWrenchable.playRemoveSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof DriverSeatBlockEntity seat) {
            out.add(seat.reverser.item());
        }

        return out;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(REVERSER) ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public Class<DriverSeatBlockEntity> getBlockEntityClass() {
        return DriverSeatBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DriverSeatBlockEntity> getBlockEntityType() {
        return ETBlockEntities.DRIVER_SEAT.get();
    }

    private static ItemInteractionResult paint(BlockState state, Level level, BlockPos pos, DyeColor dye) {
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(COLOR, dye));
            level.playSound((Player)null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    static {
        for (Direction d : Plane.HORIZONTAL) {
            SHAPES.put(d, Shapes.or(turned(d, 2.0, 0.0, 1.0, 14.0, 8.5, 13.0), turned(d, 2.0, 8.5, 10.5, 14.0, 27.0, 16.0)));
            WITH_REVERSER.put(d, Shapes.or(SHAPES.get(d), turned(d, 11.9, 9.6, 2.5, 15.5, 12.6, 6.7)));
        }
    }
}
