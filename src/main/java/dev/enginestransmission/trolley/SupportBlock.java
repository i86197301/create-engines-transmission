package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Holds the wires of the overhead line: insulators on a beam, with an arm to the nearest pole, wall or ceiling. Looks along the line. */
public class SupportBlock extends FittingBlock {
    public static final EnumProperty<SupportBlock.Wires> WIRES = EnumProperty.create("wires", SupportBlock.Wires.class);
    private static final VoxelShape ALONG_Z = Block.box(2.0, 6.5, 5.0, 14.0, 16.0, 11.0);
    private static final VoxelShape ALONG_X = Block.box(5.0, 6.5, 2.0, 11.0, 16.0, 14.0);

    public SupportBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(WIRES, SupportBlock.Wires.TWO));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(SupportBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, WIRES);
    }

    /** With a pole near, the line runs across the arm, the way the player looks more. */
    @Override
    protected List<BlockState> placements(BlockPlaceContext ctx) {
        Direction to = ctx.getHorizontalDirection();
        Vec3i pole = LineAnchor.nearestPole(ctx.getLevel(), ctx.getClickedPos());
        if (pole != null) {
            Direction.Axis arm = Math.abs(pole.getX()) > Math.abs(pole.getZ()) ? Direction.Axis.X : Direction.Axis.Z;
            for (Direction d : ctx.getNearestLookingDirections()) {
                if (d.getAxis().isHorizontal() && d.getAxis() != arm) {
                    to = d;
                    break;
                }
            }
        }

        return List.of(this.defaultBlockState().setValue(FACING, to));
    }

    @Override
    public FittingLayout layout(BlockState state) {
        return FittingLayout.ofSupport(state.getValue(WIRES) == SupportBlock.Wires.TWO);
    }

    @Override
    public FittingLayout.Cell cell(BlockState state) {
        return MASTER;
    }

    @Override
    protected BlockState at(BlockState state, FittingLayout.Cell cell) {
        return state;
    }

    @Override
    public double safeSpeed(BlockState state) {
        return 1000.0;
    }

    @Override
    public int length(BlockState state) {
        return 1;
    }

    @Override
    protected List<BlockState> shapes(BlockState state) {
        List<BlockState> out = new ArrayList<>();
        out.add(state.cycle(WIRES));
        return out;
    }

    @Override
    public String shapeKey(BlockState state) {
        return "support." + state.getValue(WIRES).getSerializedName();
    }

    @Override
    public List<Component> about() {
        return List.of(
            Component.translatable("create_engines_transmission.fitting.support.reach", LineAnchor.REACH).withStyle(ChatFormatting.AQUA),
            Component.translatable("create_engines_transmission.fitting.support.place", LineAnchor.REACH).withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    @Override
    protected Component goggleText(FittingBlockEntity be) {
        LineAnchor a = be.anchor();
        String key = "create_engines_transmission.fitting.support.";
        return a == null
            ? Component.translatable(key + "nothing", LineAnchor.REACH)
            : Component.translatable(key + a.kind().key(), Math.max(1, Math.round(a.length())));
    }

    /** An empty hand changes how many wires it holds, but not while some are hooked to it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && player.mayBuild()) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);
            for (int i = 0; i < 2; i++) {
                InWorldNode n = new InWorldNode(i, pos);
                if (sd.getNodeData(n) != null && !sd.getConnections(n).isEmpty()) {
                    player.displayClientMessage(Component.translatable("create_engines_transmission.fitting.support.hooked"), true);
                    return InteractionResult.SUCCESS;
                }
            }
        }

        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
    }

    public enum Wires implements StringRepresentable {
        TWO,
        ONE;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
