package dev.enginestransmission.engine;

import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.electric.StarterDevice;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.util.StandingDrops;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;

public class EngineBlock extends KineticBlock implements IBE<EngineBlockEntity>, ElectricalDeviceBlock<StarterDevice> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final int MAX_CELLS = 10;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 9);
    public static final BooleanProperty FRONT_JOINED = BooleanProperty.create("front_joined");
    public static final BooleanProperty REAR_JOINED = BooleanProperty.create("rear_joined");
    public static final BooleanProperty TURBO = BooleanProperty.create("turbo");
    public final EngineType type;
    private final Map<Direction, VoxelShape[]> shapes = new EnumMap<>(Direction.class);
    /** Outlines of a small engine with turbines on it, by where it looks, its block and the grade. */
    private final Map<Integer, VoxelShape> withTurbines = new ConcurrentHashMap<>();
    public static final int NODE_30 = 0;
    public static final int NODE_31 = 1;
    public static final int NODE_50 = 2;
    public static final int NODE_15 = 3;
    public static final int NODE_W = 4;
    public static final int NODE_THROTTLE = 5;
    private static final String[] NODE_KEYS = new String[]{"30", "31", "50", "15", "w", "throttle"};
    static boolean removingBig;

    public EngineBlock(EngineType type, Properties props) {
        super(props);
        this.type = type;
        this.registerDefaultState(
            this.defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(CELL, 0)
                .setValue(FRONT_JOINED, false)
                .setValue(REAR_JOINED, false)
                .setValue(TURBO, false)
        );

        for (Direction d : Plane.HORIZONTAL) {
            if (type.big) {
                break;
            }

            VoxelShape[] arr = new VoxelShape[type.length()];

            for (int i = 0; i < arr.length; i++) {
                arr[i] = rotatedBox(type.cellBoxes()[i], d);
            }

            this.shapes.put(d, arr);
        }
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, CELL, FRONT_JOINED, REAR_JOINED, TURBO);
    }

    static VoxelShape rotatedBox(float[] b, Direction facing) {
        double x1 = b[0];
        double y1 = b[1];
        double z1 = b[2];
        double x2 = b[3];
        double y2 = b[4];
        double z2 = b[5];

        int turns = switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };

        for (int i = 0; i < turns; i++) {
            double nx1 = 16.0 - z2;
            double nx2 = 16.0 - z1;
            double nz1 = x1;
            double nz2 = x2;
            x1 = nx1;
            x2 = nx2;
            z1 = nz1;
            z2 = nz2;
        }

        return Block.box(x1, y1, z1, x2, y2, z2);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape s = this.engineShape(state, level, pos);
        return state.getValue(CELL) == 0 ? EngineMounts.with(s, level, pos, this.type, state.getValue(FACING), 1, 0) : s;
    }

    private VoxelShape engineShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (this.type.big) {
            return BigEngineShapes.shape(this.type, state.getValue(FACING), state.getValue(CELL), 1, 0, this.turbine(level, state, pos));
        }

        int turbine = this.turbine(level, state, pos);
        VoxelShape own = this.smallShape(state);
        return turbine == 0
            ? own
            : this.withTurbines
                .computeIfAbsent(
                    state.getValue(FACING).get2DDataValue() * 1000 + state.getValue(CELL) * 10 + turbine,
                    k -> BigEngineShapes.withTurbines(
                        own, this.type, state.getValue(FACING), turbine, new double[]{-16.0, 0.0, state.getValue(CELL) * 16}, new double[]{48.0, 32.0, 16.0}
                    )
                );
    }

    private VoxelShape smallShape(BlockState state) {
        VoxelShape[] arr = this.shapes.get(state.getValue(FACING));
        return arr[Math.min(state.getValue(CELL), arr.length - 1)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.type.big ? BigEngineShapes.shape(this.type, state.getValue(FACING), state.getValue(CELL), 1, 0) : Shapes.join(this.smallShape(state), Shapes.block(), BooleanOp.AND);
    }

    @Override
    public SimulatedDeviceType<StarterDevice> getDevice() {
        return ETDevices.STARTER.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        if (!this.type.big && state.getValue(CELL) == 0) {
            Map<Integer, Vec3> out = new LinkedHashMap<>();

            for (int i = 0; i <= 5; i++) {
                out.put(i, this.terminal(state, i));
            }

            return out;
        } else {
            return Map.of();
        }
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return !this.type.big && node >= 0 && node <= 5 ? this.terminal(state, node) : null;
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return nodeLabel(node);
    }

    public static MutableComponent nodeLabel(int node) {
        return Component.translatable("create_engines_transmission.engine.node." + NODE_KEYS[Math.max(0, Math.min(5, node))]);
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return node == 5 == ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.1F;
    }

    private Vec3 terminal(BlockState state, int node) {
        float[] t = this.type.terminals();
        return toBlock(t[node * 3], t[node * 3 + 1], t[node * 3 + 2], state.getValue(FACING));
    }

    public static Vec3 toBlock(double x, double y, double z, Direction facing) {
        int turns = switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };

        for (int i = 0; i < turns; i++) {
            double nx = 16.0 - z;
            z = x;
            x = nx;
        }

        return new Vec3(x / 16.0, y / 16.0, z / 16.0);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !this.type.big && state.getValue(CELL) == 0 && !level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (!this.type.big && state.getValue(CELL) == 0) {
            this.ensureNodesExist(level, pos, state);
        }
    }

    static void removeStarterWires(Level level, BlockPos frontPos) {
        if (level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (InWorldNodeData node : sd.getNodesAt(frontPos)) {
                for (InWorldNodeConnection c : sd.getConnections(node)) {
                    sd.removeAndDropConnection(c);
                }
            }

            sd.removeNodes(frontPos);
        }
    }

    @Nullable
    public static EngineType typeAt(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof EngineBlock eb) {
            return eb.type;
        } else if (s.getBlock() instanceof BigCasingBlock cb) {
            BlockPos crank = cb.crankPos(s, pos);
            return level.getBlockState(crank).getBlock() instanceof EngineBlock eb ? eb.type : null;
        } else {
            return null;
        }
    }

    @Nullable
    public static EngineBlockEntity controllerAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }

        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof BigCasingBlock cb) {
            pos = cb.crankPos(s, pos);
        }

        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof EngineBlockEntity e ? e.controller() : null;
    }

    public static Direction back(BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    public static BlockPos cellPos(BlockPos front, Direction facing, int cell) {
        return front.relative(facing.getOpposite(), cell);
    }

    public static BlockPos frontPos(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(FACING), state.getValue(CELL));
    }

    public BlockPos controllerPos(BlockState state, BlockPos pos) {
        return cellPos(frontPos(state, pos), state.getValue(FACING), this.type.rearCell());
    }

    public boolean isController(BlockState state) {
        return state.getValue(CELL) == this.type.rearCell();
    }

    private boolean sameEngineAt(Direction face, BlockState neighbour) {
        return neighbour.is(this) && this.isShaftEnd(neighbour, face.getOpposite());
    }

    public BlockState withJoins(BlockState state, LevelAccessor level, BlockPos pos) {
        Direction front = state.getValue(FACING);
        Direction back = front.getOpposite();
        if (this.isShaftEnd(state, front)) {
            state = state.setValue(FRONT_JOINED, this.sameEngineAt(front, level.getBlockState(pos.relative(front))));
        }

        if (this.isShaftEnd(state, back)) {
            state = state.setValue(REAR_JOINED, this.sameEngineAt(back, level.getBlockState(pos.relative(back))));
        }

        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (this.isShaftEnd(state, dir)) {
            BooleanProperty prop = dir == state.getValue(FACING) ? FRONT_JOINED : REAR_JOINED;
            state = state.setValue(prop, this.sameEngineAt(dir, neighbour));
        }

        return super.updateShape(state, dir, neighbour, level, pos, neighbourPos);
    }

    /** The turbine on the engine that this block belongs to: 1 to 3, 0 = none. */
    public int turbine(BlockGetter level, BlockState state, BlockPos pos) {
        if (!state.getValue(TURBO)) {
            return 0;
        }

        return level.getBlockEntity(this.controllerPos(state, pos)) instanceof EngineBlockEntity e ? e.turbine() : Turbines.MOST;
    }

    public void setTurbine(Level level, BlockState state, BlockPos pos, int mk) {
        if (level.getBlockEntity(this.controllerPos(state, pos)) instanceof EngineBlockEntity e) {
            e.setTurbine(mk);
        }

        boolean turbo = mk > 0;
        BlockPos front = frontPos(state, pos);
        Direction facing = state.getValue(FACING);

        for (int i = 0; i < this.type.length(); i++) {
            BlockPos p = cellPos(front, facing, i);
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(CELL) == i) {
                level.setBlock(p, s.setValue(TURBO, turbo), 3);
            }
        }
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == this.getRotationAxis(state);
    }

    public boolean isShaftEnd(BlockState state, Direction face) {
        int cell = state.getValue(CELL);
        return cell == 0 && face == state.getValue(FACING) || cell == this.type.rearCell() && face == back(state);
    }

    @Override
    public Class<EngineBlockEntity> getBlockEntityClass() {
        return EngineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends EngineBlockEntity> getBlockEntityType() {
        return ETBlockEntities.ENGINE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (!AllItems.WRENCH.isIn(stack) && !Wiring.isWireItem(stack)) {
            EngineMounts mounts = EngineMounts.at(level, frontPos(state, pos));
            if (mounts != null && mounts.useItem(stack, level, player)) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }

            if (Turbines.mk(stack) > 0) {
                return this.installTurbine(stack, state, level, pos, player);
            } else {
                if (!FluidUtil.getFluidHandler(stack).isPresent()) {
                    return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
                }

                if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }

                if (level.isClientSide) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.engine.no_fuel_fit"), true);
                }

                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        } else {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        EngineMounts mounts = EngineMounts.at(level, frontPos(state, pos));
        return mounts == null ? InteractionResult.PASS : mounts.click(level, player, state.getValue(FACING), hit.getLocation());
    }

    public List<ItemStack> drops(Level level, BlockState state, BlockPos pos) {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(this));
        if (state.getValue(TURBO)) {
            out.add(Turbines.stack(this.turbine(level, state, pos)));
        }

        EngineMounts mounts = EngineMounts.at(level, frontPos(state, pos));
        if (mounts != null) {
            out.addAll(mounts.drops());
        }

        return out;
    }

    /** Puts a turbine on. Another one that is already there comes back. */
    public ItemInteractionResult installTurbine(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        int mk = Turbines.mk(stack);
        int old = this.turbine(level, state, pos);
        if (mk == old) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.engine.has_turbine", Turbines.name(old)), true);
            }

            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide) {
            this.setTurbine(level, state, pos, mk);
            if (!player.isCreative()) {
                stack.shrink(1);
                if (old > 0) {
                    player.getInventory().placeItemBackInInventory(Turbines.stack(old));
                }
            }

            level.playSound((Player)null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1.0F, 0.8F);
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public InteractionResult removeTurbine(Level level, BlockState state, BlockPos pos, @Nullable Player player) {
        if (!state.getValue(TURBO)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            ItemStack turbo = Turbines.stack(this.turbine(level, state, pos));
            this.setTurbine(level, state, pos, 0);
            if (player != null) {
                player.getInventory().placeItemBackInInventory(turbo);
            } else {
                popResource(level, pos, turbo);
            }

            EngineBlock.IWrenchableSounds.play(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    public InteractionResult pickUp(Level level, BlockState state, BlockPos pos, @Nullable Player player) {
        if (level instanceof ServerLevel) {
            if (player != null && !player.isCreative()) {
                for (ItemStack s : this.drops(level, state, pos)) {
                    player.getInventory().placeItemBackInInventory(s);
                }
            }

            level.destroyBlock(pos, false);
            EngineBlock.IWrenchableSounds.play(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        InteractionResult r = takeOffMount(context.getLevel(), state, context.getClickedPos(), context);
        return r != InteractionResult.PASS ? r : this.removeTurbine(context.getLevel(), state, context.getClickedPos(), context.getPlayer());
    }

    static InteractionResult takeOffMount(Level level, BlockState state, BlockPos pos, UseOnContext context) {
        EngineMounts mounts = EngineMounts.at(level, frontPos(state, pos));
        return mounts == null ? InteractionResult.PASS : mounts.takeOff(level, context.getPlayer(), state.getValue(FACING), context.getClickLocation());
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return this.pickUp(context.getLevel(), state, context.getClickedPos(), context.getPlayer());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockPos pos = StandingDrops.pos(this, params);
        return pos == null ? List.of() : this.drops(params.getLevel(), state, pos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()) {
            for (ItemStack s : this.drops(level, state, pos)) {
                popResource(level, pos, s);
            }
        }

        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        boolean gone = !newState.is(this);
        super.onRemove(state, level, pos, newState, moved);
        if (gone && !level.isClientSide && !removingBig) {
            BlockPos front = frontPos(state, pos);
            Direction facing = state.getValue(FACING);
            if (this.type.big) {
                removingBig = true;

                try {
                    this.removeBig(level, pos, front, facing);
                } finally {
                    removingBig = false;
                }
            } else {
                removeStarterWires(level, front);

                for (int i = 0; i < this.type.length(); i++) {
                    BlockPos p = cellPos(front, facing, i);
                    BlockState s = level.getBlockState(p);
                    if (!p.equals(pos) && s.is(this) && s.getValue(FACING) == facing && s.getValue(CELL) == i) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    private void removeBig(Level level, BlockPos pos, BlockPos front, Direction facing) {
        removeStarterWires(level, BigEngineShapes.partPos(front, facing, 0, 0, 0));
        removeStarterWires(level, BigEngineShapes.partPos(front, facing, 0, 1, 1));

        for (BlockPos p : BigEngineShapes.allParts(front, facing, this.type)) {
            BlockState s = level.getBlockState(p);
            if (!p.equals(pos) && s.getBlock() instanceof BigCasingBlock cb && cb.belongsTo(s, p, front, facing)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }

        for (int i = 0; i < this.type.length(); i++) {
            BlockPos p = cellPos(front, facing, i);
            BlockState s = level.getBlockState(p);
            if (!p.equals(pos) && s.is(this) && s.getValue(FACING) == facing && s.getValue(CELL) == i) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    static final class IWrenchableSounds {
        static void play(Level level, BlockPos pos) {
            level.playSound((Player)null, pos, AllSoundEvents.WRENCH_REMOVE.getMainEvent(), SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
        }
    }
}
