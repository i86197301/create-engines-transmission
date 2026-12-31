package dev.enginestransmission.power;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.registry.ETBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The shaft of Create goes in at the back, the mod's own shaft comes out at the front. */
public class ReducerBlock extends DirectionalKineticBlock implements IBE<ReducerBlockEntity> {
    public ReducerBlock(Properties props) {
        super(props);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ctx.isSecondaryUseActive()) {
            for (Direction d : Direction.values()) {
                BlockPos p = ctx.getClickedPos().relative(d);
                BlockState s = ctx.getLevel().getBlockState(p);
                if (s.getBlock() instanceof IRotate r
                    && r.hasShaftTowards(ctx.getLevel(), p, s, d.getOpposite())
                    && (s.getBlock() instanceof EngineBlock e
                        ? e.isShaftEnd(s, d.getOpposite())
                        : ctx.getLevel().getBlockEntity(p) instanceof KineticBlockEntity k && k.getTheoreticalSpeed() != 0.0F)) {
                    return this.defaultBlockState().setValue(FACING, d.getOpposite());
                }
            }

            for (Direction d : Direction.values()) {
                BlockState s = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
                if (s.getBlock() instanceof PowerShaftBlock && s.getValue(PowerShaftBlock.AXIS) == d.getAxis()
                    || s.getBlock() instanceof GeneratorBlock && s.getValue(GeneratorBlock.FACING).getAxis() == d.getAxis()) {
                    return this.defaultBlockState().setValue(FACING, d);
                }
            }
        }

        return super.getStateForPlacement(ctx);
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public Class<ReducerBlockEntity> getBlockEntityClass() {
        return ReducerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReducerBlockEntity> getBlockEntityType() {
        return ETBlockEntities.REDUCER.get();
    }
}
