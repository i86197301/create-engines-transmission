package dev.enginestransmission.trolley;

import com.mojang.serialization.MapCodec;
import dev.enginestransmission.ETConfig;
import dev.enginestransmission.registry.ETBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InWorldNodeData;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

/** A bend of the overhead line by 30, 60 or 90 degrees: both wires go round in an arc. The wrench changes its radius, never its bend. */
public class CurveBlock extends FittingBlock {
    /** Radii, blocks, by the value of SIZE. The first three are those of the small curves that were made once and still hang. */
    private static final int[] RADII = new int[]{3, 5, 7, 8, 12, 16, 20};
    private static final int OLD_SIZES = 3;
    private static final int USUAL = 5;
    public static final EnumProperty<CurveBlock.Side> SIDE = EnumProperty.create("side", CurveBlock.Side.class);
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, RADII.length);
    /** Only in curves of 90 degrees made once: which of its blocks this is. The first block puts line parts in place of the others. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 16);
    private static int building;
    /** How far the line bends, degrees. */
    public final int bend;

    private static Properties building(Properties props, int bend) {
        building = bend;
        return props;
    }

    public CurveBlock(Properties props, int bend) {
        super(building(props, bend));
        this.bend = bend;
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(SIDE, CurveBlock.Side.LEFT).setValue(SIZE, USUAL));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new CurveBlock(p, this.bend));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, SIDE, SIZE);
        if (building == 90) {
            builder.add(PART);
        }
    }

    /** The sizes the wrench goes through: a right angle only has large ones. */
    private int[] sizes() {
        return this.bend == 90 ? new int[]{4, 5, 6, 7} : new int[]{2, 4, 5, 6, 7};
    }

    @Override
    protected List<BlockState> placements(BlockPlaceContext ctx) {
        BlockState s = this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        CurveBlock.Side first = ctx.isSecondaryUseActive() ? CurveBlock.Side.RIGHT : CurveBlock.Side.LEFT;
        List<BlockState> out = new ArrayList<>();

        for (CurveBlock.Side side : new CurveBlock.Side[]{first, first.other()}) {
            for (int size = USUAL; size > 0; size--) {
                int now = size;
                if (IntStream.of(this.sizes()).anyMatch(i -> i == now)) {
                    out.add(s.setValue(SIDE, side).setValue(SIZE, size));
                }
            }
        }

        return out;
    }

    @Override
    public FittingLayout layout(BlockState state) {
        return FittingLayout.ofCurve(this.bend, this.length(state), state.getValue(SIDE) == CurveBlock.Side.RIGHT);
    }

    private static boolean old(BlockState state) {
        return state.hasProperty(PART) && state.getValue(PART) > 0;
    }

    @Nullable
    @Override
    Fitting here(BlockGetter level, BlockPos pos, BlockState state) {
        return old(state) ? null : super.here(level, pos, state);
    }

    @Override
    public FittingLayout.Cell cell(BlockState state) {
        return old(state) ? new FittingLayout.Cell(99, 99) : MASTER;
    }

    @Override
    protected BlockState at(BlockState state, FittingLayout.Cell cell) {
        return state;
    }

    @Override
    public boolean ofParts() {
        return true;
    }

    @Override
    boolean complete(Level level, Fitting f) {
        if (f.state().hasProperty(PART) && f.state().getValue(SIZE) <= OLD_SIZES) {
            this.renew(level, f);
        }

        return super.complete(level, f);
    }

    /** Puts line parts in place of the blocks that curves had once. Their contacts are in the same places, so the wires are hooked again as they were. */
    private void renew(Level level, Fitting f) {
        List<FittingLayout.Cell> was = oldCells(this.length(f.state()), f.state().getValue(SIDE) == CurveBlock.Side.RIGHT);
        List<FittingLayout.Cell> now = f.layout().cells;
        Map<InWorldNodeConnection, WireData> wires = new LinkedHashMap<>();

        if (level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (int i = 1; i < was.size(); i++) {
                for (InWorldNodeData node : sd.getNodesAt(f.place(was.get(i)))) {
                    for (InWorldNodeConnection w : sd.getConnections(node)) {
                        wires.putIfAbsent(w, sd.getConnectionData(w));
                    }
                }
            }

            wires.keySet().forEach(sd::removeConnectionNoDrops);
        }

        changing = true;

        try {
            for (int i = 1; i < was.size(); i++) {
                BlockPos p = f.place(was.get(i));
                if (level.getBlockState(p).equals(f.state().setValue(PART, i))) {
                    boolean stays = now.contains(was.get(i));
                    level.setBlock(p, stays ? ETBlocks.LINE_PART.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                    if (level.getBlockEntity(p) instanceof LinePartBlockEntity be) {
                        be.point(f);
                    }
                }
            }
        } finally {
            changing = false;
        }

        if (level instanceof ServerLevel sl) {
            InfrastructureSavedData sd = InfrastructureSavedData.load(sl);

            for (BlockPos p : f.places()) {
                if (level.getBlockState(p).getBlock() instanceof LineCell c) {
                    c.hang(sl, p, level.getBlockState(p));
                }
            }

            wires.forEach((w, data) -> {
                if (sd.getNodeData(w.node1()) != null && sd.getNodeData(w.node2()) != null) {
                    sd.connect(w.node1(), w.node2(), data);
                }
            });
        }
    }

    private static List<FittingLayout.Cell> oldCells(int length, boolean right) {
        Map<FittingLayout.Cell, Integer> seen = new LinkedHashMap<>();
        int samples = 512;

        for (int i = 0; i < samples; i++) {
            for (int wire = 0; wire < 2; wire++) {
                double a = (i + 0.5) / samples * Math.PI / 2.0;
                double r = length - 0.5 + (wire == 1 == right ? -0.25 : 0.25);
                double x = right ? length - r * Math.cos(a) : 1 - length + r * Math.cos(a);
                seen.merge(new FittingLayout.Cell((int)Math.floor(x), (int)Math.floor(1.0 - r * Math.sin(a))), 1, Integer::sum);
            }
        }

        double sample = (16 * length - 8) * Math.PI / 2.0 / samples;
        return seen.entrySet().stream().filter(e -> e.getValue() * sample > 2.0).map(Map.Entry::getKey).toList();
    }

    @Override
    public double safeSpeed(BlockState state) {
        return safeSpeed(state.getValue(SIZE));
    }

    private static double safeSpeed(int size) {
        return ETConfig.kmh(ETConfig.CURVE_KMH.get(RADII[size - 1]));
    }

    /** Its radius. */
    @Override
    public int length(BlockState state) {
        return RADII[state.getValue(SIZE) - 1];
    }

    @Override
    public String wrenchKey() {
        return "radius";
    }

    @Override
    protected Component wrenchedText(Fitting f) {
        return this.sizeText(f.state());
    }

    @Override
    public Component sizeText(BlockState state) {
        return Component.translatable("create_engines_transmission.fitting.radius", this.length(state), FittingBlockEntity.speed(this.safeSpeed(state)));
    }

    @Override
    public Component noRoom() {
        return Component.translatable("create_engines_transmission.fitting.no_room_curve", RADII[this.sizes()[0] - 1]);
    }

    @Override
    public List<Component> about() {
        return List.of(
            Component.translatable(
                    "create_engines_transmission.fitting.radii",
                    IntStream.of(this.sizes()).mapToObj(i -> "" + RADII[i - 1]).collect(Collectors.joining(", ")),
                    IntStream.of(this.sizes()).mapToObj(i -> "" + Math.round(safeSpeed(i) * 3.6)).collect(Collectors.joining(", "))
                )
                .withStyle(ChatFormatting.AQUA),
            Component.translatable("create_engines_transmission.fitting.tooltip_curve").withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    /** The next radius first, the smallest after the largest. */
    @Override
    protected List<BlockState> wrenched(BlockState state) {
        int[] all = this.sizes();
        int now = Arrays.binarySearch(all, state.getValue(SIZE));
        List<BlockState> out = new ArrayList<>();

        for (int i = now < 0 ? 0 : 1; i < all.length; i++) {
            out.add(state.setValue(SIZE, all[(Math.max(now, 0) + i) % all.length]));
        }

        return out;
    }

    @Override
    protected List<BlockState> shapes(BlockState state) {
        return new ArrayList<>(List.of(state.setValue(SIDE, state.getValue(SIDE).other())));
    }

    @Override
    public String shapeKey(BlockState state) {
        return "curve." + state.getValue(SIDE).getSerializedName();
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).setValue(SIDE, state.getValue(SIDE).other());
    }

    public enum Side implements StringRepresentable {
        LEFT,
        RIGHT;

        CurveBlock.Side other() {
            return this == LEFT ? RIGHT : LEFT;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
