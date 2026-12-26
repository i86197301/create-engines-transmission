package dev.enginestransmission.lock;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class IgnitionLockBlock
    extends FaceAttachedHorizontalDirectionalBlock
    implements IBE<IgnitionLockBlockEntity>,
    ElectricalDeviceBlock<LockDevice>,
    IWrenchable {
    private static final double[] STUD_X = new double[]{10.9, 8.97, 7.03, 5.1};
    private static final double STUD_Y = 1.5;
    private static final double STUD_Z = 3.3;
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public IgnitionLockBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));

        for (BlockState s : this.stateDefinition.getPossibleStates()) {
            Vec3 a = toWorld(s, 4.5, 0.0, 3.3);
            Vec3 b = toWorld(s, 11.5, 4.5, 11.5);
            this.shapes
                .put(s, Block.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)));
        }
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return simpleCodec(IgnitionLockBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    private static Vec3 toWorld(BlockState s, double x, double y, double z) {
        int turns = (s.getValue(FACING).get2DDataValue() + 2) % 4;
        if (s.getValue(FACE) == AttachFace.WALL) {
            double t = y;
            y = z;
            z = 16.0 - t;
        } else if (s.getValue(FACE) == AttachFace.CEILING) {
            y = 16.0 - y;
            z = 16.0 - z;
            turns = (turns + 2) % 4;
        }

        for (int i = 0; i < turns; i++) {
            double nx = 16.0 - z;
            z = x;
            x = nx;
        }

        return new Vec3(x, y, z);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.shapes.get(state);
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (!AllItems.WRENCH.isIn(stack) && !Wiring.isWireItem(stack)) {
            return level.getBlockEntity(pos) instanceof IgnitionLockBlockEntity be && be.lock.insert(level, pos, stack)
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        } else {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IgnitionLockBlockEntity be) {
            be.lock.click(level, pos, player, player.isShiftKeyDown());
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        if (state.getValue(FACE) == AttachFace.WALL) {
            return InteractionResult.PASS;
        }

        if (!ctx.getLevel().isClientSide) {
            ctx.getLevel().setBlock(ctx.getClickedPos(), state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
            IWrenchable.playRotateSound(ctx.getLevel(), ctx.getClickedPos());
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (level instanceof ServerLevel) {
            Player p = ctx.getPlayer();
            ItemStack drop = drop(level, pos);
            if (p == null) {
                popResource(level, pos, drop);
            } else if (!p.isCreative()) {
                p.getInventory().placeItemBackInInventory(drop);
            }

            level.destroyBlock(pos, false);
            IWrenchable.playRemoveSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    private static ItemStack drop(LevelReader level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IgnitionLockBlockEntity be ? be.lock.item() : LockItem.stack(false);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return List.of(
            params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof IgnitionLockBlockEntity be ? be.lock.item() : LockItem.stack(false)
        );
    }

    @Override
    public SimulatedDeviceType<LockDevice> getDevice() {
        return ETDevices.IGNITION_LOCK.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();

        for (int n = 0; n < STUD_X.length; n++) {
            out.put(n, this.getNodePosition(level, pos, state, n));
        }

        return out;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return node >= 0 && node < STUD_X.length ? toWorld(state, STUD_X[node], 1.5, 3.3).scale(0.0625) : null;
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        DeskBlock.Contact c = DeskBlock.Contact.byId(node);
        return c == null ? Component.literal("?") : c.label().copy();
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.1F;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        this.ensureNodesExist(level, pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this) && level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (InWorldNodeData node : sd.getNodesAt(pos)) {
                for (InWorldNodeConnection c : sd.getConnections(node)) {
                    sd.removeAndDropConnection(c);
                }
            }

            sd.removeNodes(pos);
        }

        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<IgnitionLockBlockEntity> getBlockEntityClass() {
        return IgnitionLockBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends IgnitionLockBlockEntity> getBlockEntityType() {
        return ETBlockEntities.IGNITION_LOCK.get();
    }
}
