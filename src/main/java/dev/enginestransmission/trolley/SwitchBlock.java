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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class SwitchBlock extends FittingBlock {
    public static final EnumProperty<SwitchBlock.Kind> KIND = EnumProperty.create("kind", SwitchBlock.Kind.class);
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final EnumProperty<SwitchBlock.Column> COLUMN = EnumProperty.create("column", SwitchBlock.Column.class);
    private static int building;
    public final int kmh;
    private IntegerProperty row;

    private static Properties building(Properties props, int kmh) {
        building = length(kmh);
        return props;
    }

    public static int length(int kmh) {
        return kmh / 10;
    }

    public SwitchBlock(Properties props, int kmh) {
        super(building(props, kmh));
        this.kmh = kmh;
        this.registerDefaultState(
            this.defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(KIND, SwitchBlock.Kind.LEFT)
                .setValue(RIGHT, true)
                .setValue(COLUMN, SwitchBlock.Column.MIDDLE)
                .setValue(this.row, 0)
        );
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new SwitchBlock(p, this.kmh));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        this.row = IntegerProperty.create("row", 0, building - 1);
        builder.add(FACING, KIND, RIGHT, COLUMN, this.row);
    }

    public int length() {
        return length(this.kmh);
    }

    @Override
    public int length(BlockState state) {
        return this.length();
    }

    @Override
    protected List<BlockState> placements(BlockPlaceContext ctx) {
        BlockState s = this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        BlockState left = kind(s, SwitchBlock.Kind.LEFT);
        BlockState right = kind(s, SwitchBlock.Kind.RIGHT);
        return ctx.isSecondaryUseActive() ? List.of(right, left) : List.of(left, right);
    }

    private static BlockState kind(BlockState s, SwitchBlock.Kind k) {
        return s.setValue(KIND, k).setValue(RIGHT, k.way(false) == 1);
    }

    @Override
    public FittingLayout layout(BlockState state) {
        return FittingLayout.ofSwitch(this.length(), state.getValue(KIND));
    }

    @Override
    public FittingLayout.Cell cell(BlockState state) {
        return new FittingLayout.Cell(state.getValue(COLUMN).x, -state.getValue(this.row));
    }

    @Override
    protected BlockState at(BlockState state, FittingLayout.Cell cell) {
        for (SwitchBlock.Column c : SwitchBlock.Column.values()) {
            if (c.x == cell.x()) {
                return (cell.equals(MASTER) ? state : state.setValue(RIGHT, true)).setValue(COLUMN, c).setValue(this.row, -cell.z());
            }
        }

        throw new IllegalArgumentException(cell.toString());
    }

    @Override
    protected BlockState plain(BlockState state) {
        return state.setValue(RIGHT, true);
    }

    @Override
    public int way(BlockState state) {
        return state.getValue(RIGHT) ? 1 : 0;
    }

    @Override
    public double safeSpeed(BlockState state) {
        return ETConfig.kmh(ETConfig.SWITCH_KMH.get(this.kmh));
    }

    public static Component wayName(BlockState state) {
        return Component.translatable("create_engines_transmission.fitting.way." + state.getValue(KIND).name(state.getValue(RIGHT) ? 1 : 0));
    }

    @Override
    protected List<BlockState> shapes(BlockState state) {
        List<BlockState> out = new ArrayList<>();

        for (int i = 1; i < SwitchBlock.Kind.values().length; i++) {
            out.add(kind(state, SwitchBlock.Kind.values()[(state.getValue(KIND).ordinal() + i) % SwitchBlock.Kind.values().length]));
        }

        return out;
    }

    @Override
    public String shapeKey(BlockState state) {
        return "kind." + state.getValue(KIND).getSerializedName();
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }

        SwitchBlock.Kind k = state.getValue(KIND);
        SwitchBlock.Column c = state.getValue(COLUMN);
        BlockState s = super.mirror(state, mirror)
            .setValue(KIND, k == SwitchBlock.Kind.LEFT ? SwitchBlock.Kind.RIGHT : (k == SwitchBlock.Kind.RIGHT ? SwitchBlock.Kind.LEFT : k))
            .setValue(COLUMN, c == SwitchBlock.Column.LEFT ? SwitchBlock.Column.RIGHT : (c == SwitchBlock.Column.RIGHT ? SwitchBlock.Column.LEFT : c));
        return this.cell(state).equals(MASTER) ? s.setValue(RIGHT, !state.getValue(RIGHT)) : s;
    }

    public enum Column implements StringRepresentable {
        MIDDLE(0),
        LEFT(-1),
        RIGHT(1);

        final int x;

        Column(int x) {
            this.x = x;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Kind implements StringRepresentable {
        LEFT,
        RIGHT,
        BOTH;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        int way(boolean powered) {
            return this == LEFT ? (powered ? 0 : 1) : (powered ? 1 : 0);
        }

        String name(int way) {
            return way == 0 ? (this == RIGHT ? "straight" : "left") : (this == LEFT ? "straight" : "right");
        }
    }
}
