package dev.enginestransmission.battery;

import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlock;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorBlockEntity;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorDevice;
import com.george_vi.electroenergetics.content.accumulator.AccumulatorStack;
import com.george_vi.electroenergetics.devices.device.SimulatedDeviceType;
import com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator;
import com.george_vi.electroenergetics.foundation.nodes.NodeConfigurator.Builder;
import dev.enginestransmission.registry.ETBlockEntities;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETDevices;
import java.util.Map;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BigAccumulatorBlock extends AccumulatorBlock {
    private static final NodeConfigurator SINGLE = new Builder().add(4.0F, 16.0F, 8.0F).add(12.0F, 16.0F, 8.0F).simple();
    private static final NodeConfigurator PARALLEL = new Builder()
        .add(4.0F, 16.0F, 4.0F)
        .add(12.0F, 16.0F, 4.0F)
        .add(4.0F, 16.0F, 12.0F)
        .add(12.0F, 16.0F, 12.0F)
        .simple();
    private static final NodeConfigurator OPPOSITE = new Builder()
        .add(12.0F, 16.0F, 4.0F)
        .add(4.0F, 16.0F, 4.0F)
        .add(4.0F, 16.0F, 12.0F)
        .add(12.0F, 16.0F, 12.0F)
        .simple();
    private static final VoxelShaper SHAPE_SINGLE = new com.simibubi.create.AllShapes.Builder(Block.box(0.0, 0.0, 4.0, 16.0, 16.0, 12.0)).forDirectional();
    private static final VoxelShaper SHAPE_SINGLE_ROLL = new com.simibubi.create.AllShapes.Builder(Block.box(4.0, 0.0, 0.0, 12.0, 16.0, 16.0)).forDirectional();
    public final int volts;
    public final boolean tall;

    public BigAccumulatorBlock(Properties props, int volts, boolean tall) {
        super(props);
        this.volts = volts;
        this.tall = tall;
    }

    public int size() {
        return this.tall ? 4 : 2;
    }

    public double capacity() {
        return Accumulators.capacity(this.volts, this.size());
    }

    public double internalResistance() {
        return Accumulators.resistance(this.size());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return cellShape(state);
    }

    public static VoxelShape cellShape(BlockState state) {
        if (state.getValue(STACK).isDouble()) {
            return Shapes.block();
        }

        Direction f = state.getValue(FACING);
        return state.getValue(ROLL) ? SHAPE_SINGLE_ROLL.get(f) : SHAPE_SINGLE.get(f);
    }

    private static NodeConfigurator nodes(BlockState state) {
        NodeConfigurator n = switch ((AccumulatorStack)state.getValue(STACK)) {
            case SINGLE -> SINGLE;
            case DOUBLE_PARALLEL -> PARALLEL;
            case DOUBLE_OPPOSITE -> OPPOSITE;
        };
        return n.scale(state.getValue(FLIP) ? -1.0 : 1.0, 1.0, 1.0).rotate(new Vec3(0.0, state.getValue(ROLL) ? 90.0 : 0.0, 0.0));
    }

    @Override
    public Map<Integer, Vec3> getNodePositions(Level level, BlockPos pos, BlockState state) {
        return nodes(state).getNodes(state.getValue(FACING));
    }

    @Override
    public Vec3 getNodePosition(Level level, BlockPos pos, BlockState state, int id) {
        return nodes(state).getNodePos(state.getValue(FACING), id);
    }

    public static BlockPos basePos(BlockPos head, BlockState state) {
        return head.relative(state.getValue(FACING).getOpposite());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (this.tall && !newState.is(this)) {
            BlockPos base = basePos(pos, state);
            BlockState bs = level.getBlockState(base);
            if (bs.is(ETBlocks.TALL_ACCUMULATOR_BASE.get()) && bs.getValue(TallAccumulatorBaseBlock.FACING) == state.getValue(FACING)) {
                level.setBlock(base, Blocks.AIR.defaultBlockState(), 3);
            }
        }

        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return this.tall ? InteractionResult.PASS : super.onWrenched(state, context);
    }

    @Override
    public SimulatedDeviceType<AccumulatorDevice> getDevice() {
        SimulatedDeviceType<?> type = ETDevices.ACCUMULATOR.get();
        return (SimulatedDeviceType<AccumulatorDevice>)type;
    }

    @Override
    public Class<AccumulatorBlockEntity> getBlockEntityClass() {
        return (Class<AccumulatorBlockEntity>)(Class<?>)BigAccumulatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AccumulatorBlockEntity> getBlockEntityType() {
        return ETBlockEntities.ACCUMULATOR.get();
    }
}
