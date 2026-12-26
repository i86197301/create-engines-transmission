package dev.enginestransmission.desk;

import com.george_vi.electroenergetics.CEEBlocks;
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
import dev.enginestransmission.client.DeskHold;
import dev.enginestransmission.client.DeskLabelScreen;
import dev.enginestransmission.client.DeskScreen;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.lock.LockItem;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.util.Reach;
import dev.enginestransmission.util.StandingDrops;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class DeskBlock extends HorizontalDirectionalBlock implements IBE<DeskBlockEntity>, ElectricalDeviceBlock<DeskDevice>, IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LOCK = BooleanProperty.create("lock");
    public static final BooleanProperty THROTTLE_LEVER = BooleanProperty.create("throttle_lever");
    public static final BooleanProperty TACHOMETER = BooleanProperty.create("tachometer");
    public static final BooleanProperty AMMETER = BooleanProperty.create("ammeter");
    /** Whether the same desk goes on to the driver's right and left. */
    public static final BooleanProperty JOINED_RIGHT = BooleanProperty.create("joined_right");
    public static final BooleanProperty JOINED_LEFT = BooleanProperty.create("joined_left");
    public static final int THROTTLE_STEP = 4;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public DeskBlock(Properties props) {
        super(props);
        this.registerDefaultState(
            this.defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(LOCK, false)
                .setValue(THROTTLE_LEVER, false)
                .setValue(TACHOMETER, false)
                .setValue(AMMETER, false)
                .setValue(JOINED_RIGHT, false)
                .setValue(JOINED_LEFT, false)
        );

        for (Direction d : Plane.HORIZONTAL) {
            this.shapes.put(d, DeskGeometry.Shape.of(d, null));
        }
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(DeskBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, LOCK, THROTTLE_LEVER, TACHOMETER, AMMETER, JOINED_RIGHT, JOINED_LEFT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return joined(ctx.getLevel(), ctx.getClickedPos(), this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()));
    }

    /** The place so many blocks to the driver's left of a desk (to the right if below 0). */
    private static BlockPos aside(BlockPos pos, BlockState state, int places) {
        return pos.relative(state.getValue(FACING).getClockWise(), places);
    }

    private static boolean goesOn(BlockGetter level, BlockPos pos, BlockState state, int places) {
        BlockState there = level.getBlockState(aside(pos, state, places));
        return there.getBlock() instanceof DeskBlock && there.getValue(FACING) == state.getValue(FACING);
    }

    public static BlockState joined(BlockGetter level, BlockPos pos, BlockState state) {
        return state.setValue(JOINED_RIGHT, goesOn(level, pos, state, -1)).setValue(JOINED_LEFT, goesOn(level, pos, state, 1));
    }

    /** The desk so many places to the driver's left that faces the same way, if there is one. */
    @Nullable
    static DeskBlockEntity beside(Level level, BlockPos pos, BlockState state, int places) {
        BlockPos at = aside(pos, state, places);
        return level.isLoaded(at) && goesOn(level, pos, state, places) && level.getBlockEntity(at) instanceof DeskBlockEntity be ? be : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState there, LevelAccessor level, BlockPos pos, BlockPos at) {
        return from.getAxis() == state.getValue(FACING).getClockWise().getAxis() ? joined(level, pos, state) : state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state.rotate(mirror.getRotation(state.getValue(FACING)));
        return mirror == Mirror.NONE ? out : out.setValue(JOINED_RIGHT, state.getValue(JOINED_LEFT)).setValue(JOINED_LEFT, state.getValue(JOINED_RIGHT));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof DeskBlockEntity be ? be.shape() : this.shapes.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.shapes.get(state.getValue(FACING));
    }

    @Nullable
    public static DeskGeometry.Aim aim(BlockState state, BlockPos pos, Vec3 hit, DeskBlockEntity be) {
        return DeskGeometry.aim(state.getValue(FACING), pos, hit, be.items());
    }

    /** What is aimed at on a row of desks. An instrument over the seam belongs to the desk it was put on, also when the other one is hit. */
    public record Spot(DeskBlockEntity desk, DeskGeometry.Aim aim) {
        @Nullable
        public Placed item() {
            return this.aim.item();
        }

        public BlockPos pos() {
            return this.desk.getBlockPos();
        }
    }

    @Nullable
    public static DeskBlock.Spot spot(DeskBlockEntity be, Vec3 hit) {
        DeskGeometry.Aim own = aim(be.getBlockState(), be.getBlockPos(), hit, be);

        for (int i = -1; i <= 1 && (own == null || own.item() == null); i += 2) {
            DeskBlockEntity d = be.beside(i);
            DeskGeometry.Aim at = d == null ? null : aim(d.getBlockState(), d.getBlockPos(), hit, d);
            if (at != null && at.item() != null) {
                return new DeskBlock.Spot(d, at);
            }
        }

        return own == null ? null : new DeskBlock.Spot(be, own);
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
            DeskBlock.Instrument put = DeskBlock.Instrument.of(stack);
            if (put != null) {
                DeskBlock.Spot spot = spot(be, hit.getLocation());
                DeskGeometry.Aim at = be.placeAt(put, spot == null ? null : spot.aim(), PixelSnap.on(player));
                String problem = be.placeProblem(put, at);
                if (problem != null) {
                    if (level.isClientSide) {
                        player.displayClientMessage(Component.translatable("create_engines_transmission.desk.place." + problem), true);
                    }

                    return ItemInteractionResult.CONSUME;
                } else {
                    if (!level.isClientSide) {
                        be.put(put, at.u(), at.v(), stack);
                        if (!player.isCreative()) {
                            stack.shrink(1);
                        }

                        level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
                    }

                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            } else if (!keyIn(be, level, stack)) {
                return !AllItems.WRENCH.isIn(stack) && !Wiring.isWireItem(stack)
                    ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            } else {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        } else {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
    }

    /** A key goes into the first lock or reverser of the row that waits for one. */
    private static boolean keyIn(DeskBlockEntity be, Level level, ItemStack stack) {
        List<DeskBlockEntity> all = new ArrayList<>(be.row());
        all.remove(be);
        all.addFirst(be);

        for (DeskBlockEntity d : all) {
            if (d.has(DeskBlock.Instrument.LOCK) && d.lock.insert(level, d.getBlockPos(), stack)
                || d.has(DeskBlock.Instrument.REVERSER) && d.reverser.insert(level, d.getBlockPos(), stack)) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos hitPos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(hitPos) instanceof DeskBlockEntity hitDesk)) {
            return InteractionResult.PASS;
        } else {
            DeskBlock.Spot spot = spot(hitDesk, hit.getLocation());
            Placed at = spot == null ? null : spot.item();
            DeskBlockEntity be = spot == null ? hitDesk : spot.desk();
            BlockPos pos = be.getBlockPos();
            if (at != null) {
                switch (at.kind) {
                    case LOCK:
                        if (!level.isClientSide) {
                            be.lock.click(level, pos, player, player.isShiftKeyDown());
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case THROTTLE:
                    case MOTOR_CONTROLLER:
                        boolean motor = at.kind == DeskBlock.Instrument.MOTOR_CONTROLLER;
                        int was = motor ? be.motorControl.lever() : be.throttle();
                        int t = Math.max(0, Math.min(100, was + (player.isShiftKeyDown() ? -4 : 4)));
                        if (!level.isClientSide && t != was) {
                            if (motor) {
                                be.motorControl.setLever(t);
                            } else {
                                be.setThrottle(t);
                            }

                            level.playSound((Player)null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.15F, 0.7F + t * 0.006F);
                        }

                        if (level.isClientSide) {
                            MutableComponent say = Component.translatable("create_engines_transmission.desk." + (motor ? "controller" : "throttle"), t);
                            player.displayClientMessage(
                                player.isPassenger() ? say.append(Component.translatable("create_engines_transmission.desk.lever_wheel")) : say, true
                            );
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case TACHOMETER:
                    case AMMETER:
                    default:
                        break;
                    case STEERING_WHEEL:
                    case GAS_PEDAL:
                    case BRAKE_PEDAL:
                        if (at.kind == DeskBlock.Instrument.STEERING_WHEEL && player.isShiftKeyDown()) {
                            if (!level.isClientSide) {
                                be.setSteer(0.0F);
                            }
                        } else if (level.isClientSide) {
                            DeskHold.use(pos, at.kind);
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case ROUTE_SELECTOR:
                        if (!level.isClientSide) {
                            be.turnRoute(spot.aim().u() > at.u ? -1 : 1);
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case REVERSER:
                        if (!level.isClientSide) {
                            be.reverser
                                .click(
                                    level,
                                    pos,
                                    player,
                                    DeskGeometry.onPlate(state.getValue(FACING), pos, at, 0.5, Reach.eye(player, pos), hit.getLocation()) > at.v ? 1 : -1,
                                    player.isShiftKeyDown()
                                );
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case PARKING_BRAKE:
                        if (!level.isClientSide) {
                            be.pullParkingBrake(player);
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case DOOR_BUTTON:
                        if (!level.isClientSide) {
                            be.pressDoors(player);
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                    case SWITCH:
                    case DOUBLE_SWITCH:
                    case MOMENTARY_SWITCH:
                    case EMERGENCY_STOP:
                        if (player.isShiftKeyDown()) {
                            if (level.isClientSide) {
                                DeskLabelScreen.open(pos, at);
                            }
                        } else if (!level.isClientSide) {
                            be.clickSwitch(at);
                        }

                        return InteractionResult.sidedSuccess(level.isClientSide);
                }
            }

            if (be.row().stream().allMatch(d -> d.items().isEmpty())) {
                return InteractionResult.PASS;
            }

            if (level.isClientSide) {
                DeskScreen.open(pos);
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        DeskBlock.Spot at = level.getBlockEntity(ctx.getClickedPos()) instanceof DeskBlockEntity be ? spot(be, ctx.getClickLocation()) : null;
        if (at == null || at.item() == null) {
            return IWrenchable.super.onWrenched(state, ctx);
        }

        BlockPos pos = at.pos();

        if (!level.isClientSide) {
            ItemStack off = at.desk().takeOff(at.item());
            Player p = ctx.getPlayer();
            if (p == null || !p.isCreative()) {
                give(level, pos, p, off);
            }

            IWrenchable.playRemoveSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (level instanceof ServerLevel) {
            Player p = ctx.getPlayer();
            if (p == null || !p.isCreative()) {
                for (ItemStack s : this.drops(level, pos)) {
                    give(level, pos, p, s);
                }
            }

            level.destroyBlock(pos, false);
            IWrenchable.playRemoveSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    private static void give(Level level, BlockPos pos, Player p, ItemStack s) {
        if (p != null) {
            p.getInventory().placeItemBackInInventory(s);
        } else {
            popResource(level, pos, s);
        }
    }

    public List<ItemStack> drops(Level level, BlockPos pos) {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(this));
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
            for (Placed p : be.items()) {
                out.add(be.itemOf(p));
            }
        }

        return out;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        BlockPos pos = StandingDrops.pos(this, params);
        return pos == null ? List.of() : this.drops(params.getLevel(), pos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()) {
            for (ItemStack s : this.drops(level, pos)) {
                popResource(level, pos, s);
            }
        }

        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public SimulatedDeviceType<DeskDevice> getDevice() {
        return ETDevices.DESK.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
            for (DeskBlock.Stud s : be.studs()) {
                out.put(s.id, node(state, s));
            }
        }

        return out;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        DeskBlock.Stud s = level.getBlockEntity(pos) instanceof DeskBlockEntity be ? be.stud(node) : null;
        return s == null ? null : node(state, s);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity be) {
            DeskBlock.Stud s = be.stud(node);
            return s == null ? Component.literal("?") : Component.translatable("create_engines_transmission.desk.contact_full", be.title(s.item), s.label);
        } else {
            return Component.literal("?");
        }
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return DeskBlock.Contact.isCable(node) == ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.1F;
    }

    private static Vec3 node(BlockState state, DeskBlock.Stud s) {
        double[] p = DeskGeometry.toBlock(s.x, s.y, 16.0 + (s.isCable() ? 1.6 : 1.2), state.getValue(FACING));
        return new Vec3(p[0] / 16.0, p[1] / 16.0, p[2] / 16.0);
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
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity) {
            this.ensureNodesExist(level, pos, state);
        }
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
        } else if (newState.is(this) && !level.isClientSide) {
            level.scheduleTick(pos, this, 1);
        }

        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<DeskBlockEntity> getBlockEntityClass() {
        return DeskBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DeskBlockEntity> getBlockEntityType() {
        return ETBlockEntities.DESK.get();
    }

    public enum Contact {
        LOCK_30(0, DeskBlock.Instrument.LOCK, 0.85, 0.75, 11546150, "30"),
        LOCK_ACC(1, DeskBlock.Instrument.LOCK, -0.85, 0.75, 16351261, "acc"),
        LOCK_15(2, DeskBlock.Instrument.LOCK, 0.85, -0.75, 8439583, "15"),
        LOCK_50(3, DeskBlock.Instrument.LOCK, -0.85, -0.75, 16701501, "50"),
        TACHO_PLUS(4, DeskBlock.Instrument.TACHOMETER, 1.65, 0.0, 11546150, "tacho_plus"),
        TACHO_GROUND(5, DeskBlock.Instrument.TACHOMETER, 0.0, 0.0, 1908001, "tacho_ground"),
        TACHO_SIGNAL(6, DeskBlock.Instrument.TACHOMETER, -1.65, 0.0, 15790320, "tacho_signal"),
        AMMETER_IN(7, DeskBlock.Instrument.AMMETER, 1.2, 0.0, 11546150, "ammeter_in"),
        AMMETER_OUT(8, DeskBlock.Instrument.AMMETER, -1.2, 0.0, 3949738, "ammeter_out"),
        THROTTLE_CABLE(9, DeskBlock.Instrument.THROTTLE, 0.0, 0.0, 10132122, "throttle_cable"),
        SUPPLY_PLUS(10, DeskBlock.Instrument.MOTOR_CONTROLLER, 0.9, 0.9, 11546150, "supply_plus"),
        SUPPLY_MINUS(11, DeskBlock.Instrument.MOTOR_CONTROLLER, -0.9, 0.9, 1908001, "supply_minus"),
        MOTOR_1(12, DeskBlock.Instrument.MOTOR_CONTROLLER, 0.9, -0.9, 16701501, "motor_1"),
        MOTOR_2(13, DeskBlock.Instrument.MOTOR_CONTROLLER, -0.9, -0.9, 15790320, "motor_2"),
        STEERING_CABLE(14, DeskBlock.Instrument.STEERING_WHEEL, 0.0, 0.0, 10132122, "steering_cable");

        public final int id;
        public final DeskBlock.Instrument instrument;
        final double du;
        final double dv;
        final int colour;
        public final String key;

        Contact(int id, DeskBlock.Instrument instrument, double du, double dv, int colour, String key) {
            this.id = id;
            this.instrument = instrument;
            this.du = du;
            this.dv = dv;
            this.colour = colour;
            this.key = key;
        }

        /** An eye for a cable, not a contact for a wire. */
        public static boolean isCable(int id) {
            return id == THROTTLE_CABLE.id || id == STEERING_CABLE.id;
        }

        public Component label() {
            return Component.translatable("create_engines_transmission.desk.contact." + this.key);
        }

        public static DeskBlock.Contact byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : null;
        }
    }

    public enum Instrument {
        LOCK(DeskGeometry.Surface.PANEL, 0, DeskShapeData.LOCK_FOOT, DeskShapeData.LOCK_FIXED, DeskShapeData.LOCK_MOVING, DeskShapeData.LOCK_PIVOT),
        THROTTLE(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.THROTTLE_FOOT,
            DeskShapeData.THROTTLE_FIXED,
            DeskShapeData.THROTTLE_MOVING,
            DeskShapeData.THROTTLE_PIVOT
        ),
        TACHOMETER(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.TACHOMETER_FOOT,
            DeskShapeData.TACHOMETER_FIXED,
            DeskShapeData.TACHOMETER_MOVING,
            DeskShapeData.TACHOMETER_PIVOT
        ),
        AMMETER(
            DeskGeometry.Surface.PANEL, 0, DeskShapeData.AMMETER_FOOT, DeskShapeData.AMMETER_FIXED, DeskShapeData.AMMETER_MOVING, DeskShapeData.AMMETER_PIVOT
        ),
        SPEEDOMETER(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.SPEEDOMETER_FOOT,
            DeskShapeData.SPEEDOMETER_FIXED,
            DeskShapeData.SPEEDOMETER_MOVING,
            DeskShapeData.SPEEDOMETER_PIVOT
        ),
        STEERING_WHEEL(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.STEERING_WHEEL_FOOT,
            DeskShapeData.STEERING_WHEEL_FIXED,
            DeskShapeData.STEERING_WHEEL_MOVING,
            DeskShapeData.STEERING_WHEEL_PIVOT
        ),
        GAS_PEDAL(
            DeskGeometry.Surface.FRONT,
            0,
            DeskShapeData.GAS_PEDAL_FOOT,
            DeskShapeData.GAS_PEDAL_FIXED,
            DeskShapeData.GAS_PEDAL_MOVING,
            DeskShapeData.GAS_PEDAL_PIVOT
        ),
        BRAKE_PEDAL(
            DeskGeometry.Surface.FRONT,
            0,
            DeskShapeData.BRAKE_PEDAL_FOOT,
            DeskShapeData.BRAKE_PEDAL_FIXED,
            DeskShapeData.BRAKE_PEDAL_MOVING,
            DeskShapeData.BRAKE_PEDAL_PIVOT
        ),
        PARKING_BRAKE(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.PARKING_BRAKE_FOOT,
            DeskShapeData.PARKING_BRAKE_FIXED,
            DeskShapeData.PARKING_BRAKE_MOVING,
            DeskShapeData.PARKING_BRAKE_PIVOT
        ),
        ROUTE_SELECTOR(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.ROUTE_SELECTOR_FOOT,
            DeskShapeData.ROUTE_SELECTOR_FIXED,
            DeskShapeData.ROUTE_SELECTOR_MOVING,
            DeskShapeData.ROUTE_SELECTOR_PIVOT
        ),
        MOTOR_CONTROLLER(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.MOTOR_CONTROLLER_FOOT,
            DeskShapeData.MOTOR_CONTROLLER_FIXED,
            DeskShapeData.MOTOR_CONTROLLER_MOVING,
            DeskShapeData.MOTOR_CONTROLLER_PIVOT
        ),
        REVERSER(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.REVERSER_FOOT,
            DeskShapeData.REVERSER_FIXED,
            DeskShapeData.REVERSER_MOVING,
            DeskShapeData.REVERSER_PIVOT
        ),
        DOOR_BUTTON(
            DeskGeometry.Surface.PANEL,
            0,
            DeskShapeData.DOOR_BUTTON_FOOT,
            DeskShapeData.DOOR_BUTTON_FIXED,
            DeskShapeData.DOOR_BUTTON_MOVING,
            DeskShapeData.DOOR_BUTTON_PIVOT
        ),
        SWITCH(DeskGeometry.Surface.PANEL, 1, DeskShapeData.SWITCH_FOOT, DeskShapeData.SWITCH_FIXED, DeskShapeData.SWITCH_MOVING, DeskShapeData.SWITCH_PIVOT),
        DOUBLE_SWITCH(
            DeskGeometry.Surface.PANEL,
            2,
            DeskShapeData.DOUBLE_SWITCH_FOOT,
            DeskShapeData.DOUBLE_SWITCH_FIXED,
            DeskShapeData.DOUBLE_SWITCH_MOVING,
            DeskShapeData.DOUBLE_SWITCH_PIVOT
        ),
        MOMENTARY_SWITCH(
            DeskGeometry.Surface.PANEL,
            1,
            DeskShapeData.MOMENTARY_SWITCH_FOOT,
            DeskShapeData.MOMENTARY_SWITCH_FIXED,
            DeskShapeData.MOMENTARY_SWITCH_MOVING,
            DeskShapeData.MOMENTARY_SWITCH_PIVOT
        ),
        EMERGENCY_STOP(
            DeskGeometry.Surface.PANEL,
            1,
            DeskShapeData.EMERGENCY_STOP_FOOT,
            DeskShapeData.EMERGENCY_STOP_FIXED,
            DeskShapeData.EMERGENCY_STOP_MOVING,
            DeskShapeData.EMERGENCY_STOP_PIVOT
        );

        public final DeskGeometry.Surface surface;
        final int poles;
        private final double[] foot;
        final double[][] fixed;
        final double[][] moving;
        final double[] pivot;

        Instrument(DeskGeometry.Surface surface, int poles, double[] foot, double[][] fixed, double[][] moving, double[] pivot) {
            this.surface = surface;
            this.poles = poles;
            this.foot = foot;
            this.fixed = fixed;
            this.moving = moving;
            this.pivot = pivot;
        }

        public boolean isSwitch() {
            return this.poles > 0;
        }

        /** There is one driver: a second one of these on the same row would only get in the way. */
        boolean onePerRow() {
            return this == STEERING_WHEEL || this == GAS_PEDAL || this == BRAKE_PEDAL || this == PARKING_BRAKE || this == REVERSER;
        }

        public boolean ceeFrame() {
            return this.poles > 0 || this == STEERING_WHEEL;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        static DeskBlock.Instrument byId(String id) {
            for (DeskBlock.Instrument i : values()) {
                if (i.id().equals(id)) {
                    return i;
                }
            }

            return null;
        }

        public Item item() {
            return switch (this) {
                case SWITCH -> CEEBlocks.CUT_OFF_SWITCH.asItem();
                case DOUBLE_SWITCH -> CEEBlocks.DOUBLE_SWITCH.asItem();
                case MOMENTARY_SWITCH -> CEEBlocks.MOMENTARY_SWITCH.asItem();
                case EMERGENCY_STOP -> CEEBlocks.EMERGENCY_STOP_BUTTON.asItem();
                default -> (Item)ETItems.INSTRUMENTS.get(this).get();
            };
        }

        public Component title() {
            return this.isSwitch() ? this.item().getDescription() : Component.translatable("create_engines_transmission.desk.instrument." + this.id());
        }

        DeskGeometry.Rect footprint(double u, double v) {
            return new DeskGeometry.Rect(u + this.foot[0], v + this.foot[1], u + this.foot[2], v + this.foot[3]);
        }

        public double[][] fixedBoxes() {
            return this.fixed;
        }

        public double[][] movingBoxes() {
            return this.moving;
        }

        public double[] pivot() {
            return this.pivot;
        }

        @Nullable
        public static DeskBlock.Instrument of(ItemStack stack) {
            if (stack.isEmpty()) {
                return null;
            } else if (stack.getItem() instanceof InstrumentItem ii) {
                return ii.instrument;
            } else {
                if (stack.getItem() instanceof LockItem) {
                    return LOCK;
                }

                for (DeskBlock.Instrument i : values()) {
                    if (i.isSwitch() && stack.is(i.item())) {
                        return i;
                    }
                }

                return null;
            }
        }
    }

    public record Stud(int id, Placed item, double x, double y, int colour, Component label) {
        public boolean isCable() {
            return DeskBlock.Contact.isCable(this.id);
        }

        static DeskBlock.Stud of(int id, Placed item, double du, double dv, int colour, Component label) {
            double y = item.kind.surface == DeskGeometry.Surface.FRONT ? 1.1 : 1.7 + (item.v + dv - 3.0) * 0.97;
            // An instrument over the seam keeps its contacts on the back of its own desk.
            double u = Math.clamp(item.u, -item.kind.foot[0], 16.0 - item.kind.foot[2]);
            return new DeskBlock.Stud(id, item, u + du, y, colour, label);
        }
    }
}
