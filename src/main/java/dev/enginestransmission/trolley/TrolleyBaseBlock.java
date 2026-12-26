package dev.enginestransmission.trolley;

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
import dev.enginestransmission.electric.Wiring;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETDevices;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayList;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class TrolleyBaseBlock extends HorizontalDirectionalBlock implements IBE<TrolleyBaseBlockEntity>, ElectricalDeviceBlock<TrolleyDevice>, IWrenchable {
    public static final int PLUS = 0;
    public static final int MINUS = 1;
    private static final double TERMINAL_X = 4.5;
    private static final double TERMINAL_Y = 3.5;
    private static final double TERMINAL_Z = 1.5;
    private static final VoxelShape SHAPE = Block.box(0.5, 0.0, 1.0, 15.5, 13.0, 15.0);

    public TrolleyBaseBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(TrolleyBaseBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    public static int poleAt(BlockState state, BlockPos pos, Vec3 hit) {
        return new Frame(pos, Frame.turns(state.getValue(FACING)), null).own(hit).x < 0.5 ? 0 : 1;
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        return !AllItems.WRENCH.isIn(stack)
                && !Wiring.isWireItem(stack)
                && !stack.is(ETItems.TROLLEY_ROPE.get())
                && !(stack.getItem() instanceof PoleSectionItem)
                && !stack.is(ETItems.GRAPHITE_INSERT.get())
            ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof TrolleyBaseBlockEntity be) {
            if (level.isClientSide) {
                int p = poleAt(state, pos, hit.getLocation());
                player.displayClientMessage(
                    Component.translatable(
                        "create_engines_transmission.trolley.status",
                        be.poleName(p),
                        be.stateName(p),
                        Component.translatable("create_engines_transmission.trolley." + (be.poles[p].rope == null ? "hint_rope" : "hint_pull"))
                    ),
                    true
                );
            }

            return InteractionResult.sidedSuccess(level.isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        if (ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof TrolleyBaseBlockEntity be) {
            swap(be, ctx.getPlayer());
        }

        return InteractionResult.SUCCESS;
    }

    public static void swap(TrolleyBaseBlockEntity be, @Nullable Player player) {
        if (be.getLevel() != null && !be.getLevel().isClientSide) {
            be.swapSigns();
            IWrenchable.playRotateSound(be.getLevel(), be.getBlockPos());
            if (player != null) {
                player.displayClientMessage(Component.translatable("create_engines_transmission.trolley.swapped", be.poleName(0), be.poleName(1)), true);
            }
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>();
        ItemStack base = new ItemStack(this);
        out.add(base);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof TrolleyBaseBlockEntity be) {
            if (be.ropes() > 0) {
                out.add(new ItemStack(ETItems.TROLLEY_ROPE.get(), be.ropes()));
            }

            be.keepWear(base);
            for (int blocks = 1; blocks <= PoleSectionItem.LONGEST; blocks++) {
                if (be.sections(blocks) > 0) {
                    out.add(new ItemStack(PoleSectionItem.of(blocks), be.sections(blocks)));
                }
            }
        }

        return out;
    }

    @Override
    public SimulatedDeviceType<TrolleyDevice> getDevice() {
        return ETDevices.TROLLEY.get();
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();

        for (int n = 0; n <= 1; n++) {
            out.put(n, this.getNodePosition(level, pos, state, n));
        }

        return out;
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int node) {
        return node != 0 && node != 1
            ? null
            : new Frame(BlockPos.ZERO, Frame.turns(state.getValue(FACING)), null).block(new Vec3(node == 0 ? 4.5 : 11.5, 3.5, 1.5).scale(0.0625));
    }

    @Override
    public MutableComponent getNodeLabel(Level level, BlockPos pos, BlockState state, int node) {
        return Component.translatable("create_engines_transmission.trolley.terminal." + (node == 0 ? "plus" : "minus"));
    }

    @Override
    public boolean isNodeAccessible(Level level, BlockPos pos, BlockState state, int node) {
        return !ThrottleCable.holdingCable(level);
    }

    @Override
    public float getNodeSize(Level level, BlockPos pos, BlockState state, int node) {
        return 0.12F;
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
    public Class<TrolleyBaseBlockEntity> getBlockEntityClass() {
        return TrolleyBaseBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TrolleyBaseBlockEntity> getBlockEntityType() {
        return ETBlockEntities.TROLLEY_BASE.get();
    }
}
