package dev.enginestransmission.trolley;

import com.mojang.serialization.MapCodec;
import dev.enginestransmission.ETConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class CrossingBlock extends FittingBlock {
    public static final EnumProperty<CrossingBlock.Part> PART = EnumProperty.create("part", CrossingBlock.Part.class);
    public static final EnumProperty<CrossingBlock.Shape> SHAPE = EnumProperty.create("shape", CrossingBlock.Shape.class);
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 3);

    public CrossingBlock(Properties props) {
        super(props);
        this.registerDefaultState(
            this.defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, CrossingBlock.Part.MIDDLE)
                .setValue(SHAPE, CrossingBlock.Shape.SQUARE)
                .setValue(SIZE, 1)
        );
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(CrossingBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, SHAPE, SIZE);
    }

    @Override
    protected List<BlockState> placements(BlockPlaceContext ctx) {
        BlockState s = this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        return List.of(s, s.setValue(FACING, ctx.getHorizontalDirection().getClockWise()));
    }

    @Override
    public FittingLayout layout(BlockState state) {
        return FittingLayout.ofCrossing(state.getValue(SIZE), state.getValue(SHAPE).turn);
    }

    @Override
    public FittingLayout.Cell cell(BlockState state) {
        List<FittingLayout.Cell> cells = this.layout(state).cells;
        int i = state.getValue(PART).ordinal();
        return i < cells.size() ? cells.get(i) : new FittingLayout.Cell(99, 99);
    }

    @Override
    protected BlockState at(BlockState state, FittingLayout.Cell cell) {
        return state.setValue(PART, CrossingBlock.Part.values()[this.layout(state).cells.indexOf(cell)]);
    }

    @Override
    public double safeSpeed(BlockState state) {
        return ETConfig.kmh(ETConfig.CROSSING_KMH.get(this.length(state)));
    }

    @Override
    public int length(BlockState state) {
        return 2 * state.getValue(SIZE) + 1;
    }

    /** A crossing has one item for all its sizes, so here the wrench changes the size. */
    @Override
    public String wrenchKey() {
        return "size";
    }

    @Override
    protected Component wrenchedText(Fitting f) {
        return this.sizeText(f.state());
    }

    @Override
    protected List<BlockState> wrenched(BlockState state) {
        List<BlockState> out = new ArrayList<>();

        for (int i = 1; i < 3; i++) {
            out.add(state.setValue(SIZE, (state.getValue(SIZE) - 1 + i) % 3 + 1));
        }

        return out;
    }

    @Override
    protected List<BlockState> shapes(BlockState state) {
        List<BlockState> out = new ArrayList<>();

        for (int i = 1; i < CrossingBlock.Shape.values().length; i++) {
            out.add(state.setValue(SHAPE, CrossingBlock.Shape.values()[(state.getValue(SHAPE).ordinal() + i) % CrossingBlock.Shape.values().length]));
        }

        return out;
    }

    @Override
    public String shapeKey(BlockState state) {
        return "shape." + state.getValue(SHAPE).getSerializedName();
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }

        CrossingBlock.Shape s = state.getValue(SHAPE);
        FittingLayout.Cell c = this.cell(state);
        BlockState out = super.mirror(state, mirror)
            .setValue(SHAPE, s == CrossingBlock.Shape.LEFT ? CrossingBlock.Shape.RIGHT : (s == CrossingBlock.Shape.RIGHT ? CrossingBlock.Shape.LEFT : s));
        return c.x() == 0 ? out : this.at(out, new FittingLayout.Cell(-c.x(), c.z()));
    }

    public enum Part implements StringRepresentable {
        MIDDLE,
        BACK,
        FRONT,
        P3,
        P4,
        P5,
        P6,
        P7,
        P8,
        P9,
        P10,
        P11,
        P12,
        P13,
        P14,
        P15,
        P16,
        P17,
        P18,
        P19,
        P20,
        P21,
        P22,
        P23;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Shape implements StringRepresentable {
        SQUARE(0),
        LEFT(-1),
        RIGHT(1);

        final int turn;

        Shape(int turn) {
            this.turn = turn;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
