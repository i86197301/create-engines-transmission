package dev.enginestransmission.power;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A shaft that leans by 45 degrees and looks at a rotor from its corner. It does not turn: two of them hold a coil, as two straight ones do. */
public class TiltedShaftBlock extends Block implements IWrenchable {
    /** The way the rotor lies, and so the coil: the shaft leans across it. */
    public static final EnumProperty<Axis> AXIS = StatorCoilBlock.AXIS;
    public static final BooleanProperty SECOND = StatorCoilBlock.SECOND;
    private final Map<BlockState, VoxelShape> shapes;

    public TiltedShaftBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(AXIS, Axis.X).setValue(SECOND, false));
        this.shapes = this.getShapeForEachState(s -> StatorCoilBlock.slant(s.getValue(AXIS), s.getValue(SECOND), 6.0, 10.0, 9.0, 2.0));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(AXIS, SECOND);
    }

    static Vec3i looks(BlockState state) {
        return StatorCoilBlock.looks(state.getValue(AXIS), true, state.getValue(SECOND));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.shapes.get(state);
    }

    /** How surely that is the rotor to look at: a shaft with magnets, one in the line of a reducer, any shaft of Create. */
    private static int rotor(BlockState s, Axis axis) {
        if (s.getBlock() instanceof PowerShaftBlock && s.getValue(PowerShaftBlock.AXIS) == axis) {
            return s.getValue(PowerShaftBlock.MAGNET) > 0 ? 3 : 2;
        }

        return AllBlocks.SHAFT.has(s) && s.getValue(PowerShaftBlock.AXIS) == axis ? 1 : 0;
    }

    /** It looks at the rotor next to its corner. If there is none, it leans across the way the player looks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState out = this.defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis());
        int best = 0;

        for (Axis axis : Axis.values()) {
            for (Vec3i to : StatorCoilBlock.around(axis)) {
                int sure = to.distManhattan(Vec3i.ZERO) == 2 ? rotor(ctx.getLevel().getBlockState(ctx.getClickedPos().offset(to)), axis) : 0;
                if (sure > best) {
                    best = sure;
                    out = this.defaultBlockState().setValue(AXIS, axis).setValue(SECOND, StatorCoilBlock.isSecond(axis, to));
                }
            }
        }

        return out;
    }

    /** A wrench leans it the other way, then turns it to the next axis. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!level.isClientSide) {
            BlockState to = state.cycle(SECOND);
            level.setBlock(ctx.getClickedPos(), state.getValue(SECOND) ? to.cycle(AXIS) : to, 3);
            IWrenchable.playRotateSound(level, ctx.getClickedPos());
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("create_engines_transmission.tilted_shaft.hint").withStyle(ChatFormatting.GRAY));
    }

    private BlockState turned(BlockState state, UnaryOperator<Direction> how) {
        Axis axis = how.apply(Direction.fromAxisAndDirection(state.getValue(AXIS), AxisDirection.POSITIVE)).getAxis();
        return state.setValue(AXIS, axis).setValue(SECOND, StatorCoilBlock.isSecond(axis, StatorCoilBlock.turn(looks(state), how)));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return this.turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return this.turned(state, mirror::mirror);
    }
}
