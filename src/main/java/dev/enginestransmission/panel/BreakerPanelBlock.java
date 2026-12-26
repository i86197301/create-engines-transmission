package dev.enginestransmission.panel;

import com.george_vi.electroenergetics.CEESoundEvents;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.base.SimpleElectricalDeviceBlock;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import java.util.HashMap;
import java.util.Map;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BreakerPanelBlock extends SimpleElectricalDeviceBlock<BreakerPanelDevice> implements IBE<BreakerPanelBlockEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final NodeConfigurator NODES;
    private static final VoxelShaper SHAPE = new com.simibubi.create.AllShapes.Builder(Block.box(0.0, 0.0, 9.0, 16.0, 16.0, 16.0))
        .add(Block.box(0.0, 5.0, 7.0, 16.0, 11.0, 9.0))
        .forHorizontal(Direction.NORTH);

    public BreakerPanelBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static float centreX(int k) {
        return 14.0F - 4 * k;
    }

    public static int in(int k) {
        return 2 * k;
    }

    public static int out(int k) {
        return 2 * k + 1;
    }

    public static int bus(int b) {
        return 7 + b;
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return this.defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite());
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE.get(state.getValue(FACING));
    }

    static Vec3 toModel(Direction facing, Vec3 local) {
        double x = local.x;
        double y = local.y;
        double z = local.z;

        return switch (facing) {
            case SOUTH -> new Vec3(1.0 - x, y, 1.0 - z);
            case EAST -> new Vec3(z, y, 1.0 - x);
            case WEST -> new Vec3(1.0 - z, y, x);
            default -> new Vec3(x, y, z);
        };
    }

    static Vec3 fromModel(Direction facing, Vec3 m) {
        double x = m.x;
        double y = m.y;
        double z = m.z;

        return switch (facing) {
            case SOUTH -> new Vec3(1.0 - x, y, 1.0 - z);
            case EAST -> new Vec3(1.0 - z, y, x);
            case WEST -> new Vec3(z, y, 1.0 - x);
            default -> new Vec3(x, y, z);
        };
    }

    public static Vec3 moduleCentre(BlockPos pos, Direction facing, int k) {
        return fromModel(facing, new Vec3(centreX(k) / 16.0, 0.5, 0.5625)).add(Vec3.atLowerCornerOf(pos));
    }

    public static int moduleAt(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 m = toModel(state.getValue(FACING), hit.subtract(Vec3.atLowerCornerOf(pos))).scale(16.0);
        if (!(m.y < 4.5) && !(m.y > 11.5) && !(m.z > 13.5)) {
            int k = (int)Math.floor((16.0 - m.x) / 4.0);
            return k >= 0 && k < 4 ? k : -1;
        } else {
            return -1;
        }
    }

    private static PanelState stateAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BreakerPanelBlockEntity be ? be.state() : null;
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> all = new HashMap<>(NODES.getNodes(state.getValue(FACING)));
        PanelState ps = stateAt(level, pos);

        for (int k = 0; k < 4; k++) {
            if (ps == null || !ps.modules[k].present()) {
                all.remove(in(k));
                all.remove(out(k));
            }
        }

        return all;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int id) {
        return NODES.getNodePos(state.getValue(FACING), id);
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int id) {
        return id >= 8
            ? Component.translatable("create_engines_transmission.panel.node.bus", PanelState.BUS[id - 7])
            : Component.translatable("create_engines_transmission.panel.node." + (id % 2 == 0 ? "in" : "out"), id / 2 + 1);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int id) {
        return 0.1F;
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int id) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    public SimulatedDeviceType<BreakerPanelDevice> getDevice() {
        return ETDevices.BREAKER_PANEL.get();
    }

    @Override
    public CompoundTag getDefaultDeviceData(Level level, BlockPos pos, BlockState state) {
        CompoundTag tag = new CompoundTag();
        if (level.getBlockEntity(pos) instanceof BreakerPanelBlockEntity be) {
            be.localState().write(tag, level.registryAccess(), false);
        }

        return tag;
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        if (!AllItems.WRENCH.isIn(stack) && !Wiring.isWireItem(stack)) {
            int k = moduleAt(state, pos, hit.getLocation());
            if (k >= 0 && level.getBlockEntity(pos) instanceof BreakerPanelBlockEntity be && be.state().modules[k].present()) {
                if (!level.isClientSide) {
                    be.toggle(k);
                }

                return ItemInteractionResult.SUCCESS;
            } else {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
        } else {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        if (ctx.getPlayer() instanceof ServerPlayer sp && ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof BreakerPanelBlockEntity be) {
            sp.openMenu(be, buf -> buf.writeBlockPos(ctx.getClickedPos()));
        }

        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (!level.isClientSide && player != null && level.getBlockEntity(ctx.getClickedPos()) instanceof BreakerPanelBlockEntity be) {
            for (int k = 0; k < 4; k++) {
                if (be.state().modules[k].present()) {
                    player.getInventory().placeItemBackInInventory(be.state().remove(k));
                }
            }
        }

        return super.onSneakWrenched(state, ctx);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.is(this) && level instanceof ServerLevel sl) {
            if (level.getBlockEntity(pos) instanceof BreakerPanelBlockEntity be) {
                for (int k = 0; k < 4; k++) {
                    if (be.state().modules[k].present()) {
                        Block.popResource(level, pos, be.state().remove(k));
                    }
                }
            }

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

    static void playSwitch(Level level, BlockPos pos, boolean closing) {
        CEESoundEvents.playOnServer(level, pos, (closing ? CEESoundEvents.MCB_CLOSE : CEESoundEvents.MCB_TRIP).get(), 1.0F, 1.0F);
    }

    @Override
    public Class<BreakerPanelBlockEntity> getBlockEntityClass() {
        return BreakerPanelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BreakerPanelBlockEntity> getBlockEntityType() {
        return ETBlockEntities.BREAKER_PANEL.get();
    }

    static {
        com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator.Builder b = new com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator.Builder();

        for (int k = 0; k < 4; k++) {
            b.add(centreX(k), 12.0F, 12.8F);
            b.add(centreX(k), 4.0F, 12.8F);
        }

        for (int i = 0; i < 4; i++) {
            b.add(centreX(i), 15.0F, 9.4F);
        }

        NODES = b.simple(Direction.NORTH);
    }
}
