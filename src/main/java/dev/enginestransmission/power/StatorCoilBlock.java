package dev.enginestransmission.power;

import com.george_vi.electroenergetics.CEEItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import dev.enginestransmission.registry.ETBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A coil of a stator: wires that go around two shafts of Create like a belt. It lies along a rotor, and its shafts look at the rotor with their
 * ends. Up to eight of them stand around one rotor: four at its sides and four at its corners, on tilted shafts. It has no item: {@link Winder} makes it of two shafts and wire.
 */
public class StatorCoilBlock extends Block implements EntityBlock, IWrenchable {
    /** The way the coil goes, from one shaft to the other. */
    public static final EnumProperty<Axis> AXIS = BlockStateProperties.AXIS;
    /** The shafts lie along the next axis after that one in the order x, y, z, x, or along the one after the next. If tilted: between both, or across. */
    public static final BooleanProperty SECOND = BooleanProperty.create("second");
    /** At a corner of the rotor, on tilted shafts. */
    public static final BooleanProperty TILTED = BooleanProperty.create("tilted");
    /** 0 is the shaft at the negative end, 2 the one at the positive end, 1 is what is between them. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    /** How thick it looks, in eighths of a full coil. How many wires there are is in {@link StatorCoilBlockEntity}. */
    public static final IntegerProperty WIRES = IntegerProperty.create("wires", 1, 8);
    /** A coil two blocks long takes 8 wires, and 4 more with every next block. */
    private static final int WIRES_PER_BLOCK = 4;
    /** Drawn two and two, every next two over the ones before. */
    static final int IN_LAYER = 2;
    private final Map<BlockState, VoxelShape> shapes;

    public StatorCoilBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.defaultBlockState().setValue(AXIS, Axis.X).setValue(SECOND, false).setValue(TILTED, false).setValue(PART, 1).setValue(WIRES, 1));
        this.shapes = this.getShapeForEachState(StatorCoilBlock::shape);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(AXIS, SECOND, TILTED, PART, WIRES);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StatorCoilBlockEntity(pos, state);
    }

    /** How many wires fit on a coil that is so many blocks long. */
    static int most(int length) {
        return WIRES_PER_BLOCK * length;
    }

    static int wires(@Nullable BlockEntity be, BlockState state) {
        return be instanceof StatorCoilBlockEntity coil ? coil.wires() : state.getValue(WIRES);
    }

    static int wires(Level level, BlockPos pos) {
        return wires(level.getBlockEntity(pos), level.getBlockState(pos));
    }

    /** Gives all the blocks of a coil so many wires. */
    static void wind(Level level, List<BlockPos> pieces, int wires) {
        int length = pieces.size();
        int thick = Math.clamp((2 * wires + length - 1) / length, 1, 8);

        for (BlockPos p : pieces) {
            level.setBlock(p, level.getBlockState(p).setValue(WIRES, thick), 3);
            if (level.getBlockEntity(p) instanceof StatorCoilBlockEntity coil) {
                coil.set(wires);
            }
        }
    }

    private static Axis next(Axis axis) {
        return axis == Axis.X ? Axis.Y : (axis == Axis.Y ? Axis.Z : Axis.X);
    }

    /** From the rotor to the shaft, or the other way round, which is the same line. */
    static Vec3i looks(Axis along, boolean tilted, boolean second) {
        Axis u = next(along);
        int a = tilted || !second ? 1 : 0;
        int b = tilted ? (second ? -1 : 1) : 1 - a;
        return Vec3i.ZERO.relative(u, a).relative(next(u), b);
    }

    static Vec3i looks(BlockState state) {
        return looks(state.getValue(AXIS), state.getValue(TILTED), state.getValue(SECOND));
    }

    /** Whether that is the second of the two lines of its kind around this axis. */
    static boolean isSecond(Axis along, Vec3i looks) {
        int a = looks.get(next(along));
        int b = looks.get(next(next(along)));
        return a == 0 || a * b < 0;
    }

    /** The eight places around a block of a rotor. */
    static List<Vec3i> around(Axis along) {
        List<Vec3i> out = new ArrayList<>(8);

        for (int i = 0; i < 4; i++) {
            Vec3i to = looks(along, i >= 2, i % 2 == 1);
            out.add(to);
            out.add(to.multiply(-1));
        }

        return out;
    }

    BlockState of(Axis along, Vec3i looks, int part, int wires) {
        return this.defaultBlockState()
            .setValue(AXIS, along)
            .setValue(SECOND, isSecond(along, looks))
            .setValue(TILTED, looks.distManhattan(Vec3i.ZERO) == 2)
            .setValue(PART, part)
            .setValue(WIRES, wires);
    }

    static Vec3i turn(Vec3i looks, UnaryOperator<Direction> how) {
        Vec3i out = Vec3i.ZERO;

        for (Axis k : Axis.values()) {
            if (looks.get(k) != 0) {
                out = out.relative(how.apply(Direction.fromAxisAndDirection(k, looks.get(k) > 0 ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE)));
            }
        }

        return out;
    }

    static int layers(int wires) {
        return (wires + IN_LAYER - 1) / IN_LAYER;
    }

    private static VoxelShape box(Axis along, Axis shaft, double a0, double a1, double s0, double s1, double thick) {
        double[] lo = new double[3];
        double[] hi = new double[3];

        for (Axis k : Axis.values()) {
            lo[k.ordinal()] = k == along ? a0 : (k == shaft ? s0 : 8.0 - thick);
            hi[k.ordinal()] = k == along ? a1 : (k == shaft ? s1 : 8.0 + thick);
        }

        return Block.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }

    /** Something that leans: so far out along the shaft and so far to both its sides, in steps of two pixels, inside of the block. */
    static VoxelShape slant(Axis along, boolean second, double a0, double a1, double far, double thick) {
        VoxelShape out = Shapes.empty();
        Axis u = next(along);
        Axis v = next(u);

        for (int i = 0; i < 8; i++) {
            double x = i * 2 - 7;
            double lo = Math.max(-8.0, Math.max(-far * Math.sqrt(2.0) - x, x - thick * Math.sqrt(2.0)));
            double hi = Math.min(8.0, Math.min(far * Math.sqrt(2.0) - x, x + thick * Math.sqrt(2.0)));
            if (hi - lo > 0.5) {
                double[] from = new double[3];
                double[] to = new double[3];
                from[along.ordinal()] = a0;
                to[along.ordinal()] = a1;
                from[u.ordinal()] = i * 2;
                to[u.ordinal()] = i * 2 + 2;
                from[v.ordinal()] = 8.0 + (second ? -hi : lo);
                to[v.ordinal()] = 8.0 + (second ? -lo : hi);
                out = Shapes.or(out, Block.box(from[0], from[1], from[2], to[0], to[1], to[2]));
            }
        }

        return out;
    }

    private static VoxelShape shape(BlockState state) {
        Axis along = state.getValue(AXIS);
        int part = state.getValue(PART);
        double thick = 3.0 + 1.05 * layers(state.getValue(WIRES));
        if (state.getValue(TILTED)) {
            boolean second = state.getValue(SECOND);
            VoxelShape coil = slant(along, second, part == 0 ? 8.0 - thick : 0.0, part == 2 ? 8.0 + thick : 16.0, 5.0, thick);
            return part == 1 ? coil : Shapes.or(coil, slant(along, second, 6.0, 10.0, 9.0, 2.0));
        }

        Axis shaft = state.getValue(SECOND) ? next(next(along)) : next(along);
        VoxelShape coil = box(along, shaft, part == 0 ? 8.0 - thick : 0.0, part == 2 ? 8.0 + thick : 16.0, 1.6, 14.4, thick);
        return part == 1 ? coil : Shapes.or(coil, box(along, shaft, 6.0, 10.0, 0.0, 16.0, 2.0));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return this.shapes.get(state);
    }

    /** The next block of the same coil, to the negative end or to the positive one, or null. */
    @Nullable
    private static BlockPos next(Level level, BlockPos pos, BlockState state, int step) {
        if (state.getValue(PART) == (step < 0 ? 0 : 2)) {
            return null;
        }

        BlockPos to = pos.relative(state.getValue(AXIS), step);
        if (!level.isLoaded(to)) {
            return null;
        }

        BlockState s = level.getBlockState(to);
        return s.is(state.getBlock())
            && s.getValue(AXIS) == state.getValue(AXIS)
            && s.getValue(SECOND) == state.getValue(SECOND)
            && s.getValue(TILTED) == state.getValue(TILTED)
            && s.getValue(PART) != (step < 0 ? 2 : 0) ? to : null;
    }

    /** All the blocks of a coil. */
    static List<BlockPos> pieces(Level level, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>();
        out.add(pos);

        for (int step = -1; step <= 1; step += 2) {
            BlockPos p = next(level, pos, level.getBlockState(pos), step);
            while (p != null && out.size() <= Winder.REACH * 2) {
                out.add(p);
                p = next(level, p, level.getBlockState(p), step);
            }
        }

        return out;
    }

    /** The coil at this place, if it looks from there to a rotor that lies along the axis, or null. */
    @Nullable
    static BlockState beside(Level level, BlockPos rotor, Axis axis, Vec3i to) {
        BlockPos p = rotor.offset(to);
        BlockState s = level.isLoaded(p) ? level.getBlockState(p) : null;
        if (s == null || !(s.getBlock() instanceof StatorCoilBlock) || s.getValue(AXIS) != axis) {
            return null;
        }

        Vec3i looks = looks(s);
        return looks.equals(to) || looks.multiply(-1).equals(to) ? s : null;
    }

    private static BlockState without(BlockState state) {
        if (state.getValue(PART) == 1) {
            return Blocks.AIR.defaultBlockState();
        }

        Axis along = state.getValue(AXIS);
        return state.getValue(TILTED)
            ? ETBlocks.TILTED_SHAFT.get().defaultBlockState().setValue(AXIS, along).setValue(SECOND, state.getValue(SECOND))
            : AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, state.getValue(SECOND) ? next(next(along)) : next(along));
    }

    /** One block gone, and the whole coil comes off: only its shafts stay. The next block does the same for the one after it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !moved && !newState.is(this)) {
            for (int step = -1; step <= 1; step += 2) {
                BlockPos p = next(level, pos, state, step);
                if (p != null) {
                    level.setBlock(p, without(level.getBlockState(p)), 3);
                }
            }
        }

        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!level.isClientSide) {
            int wires = wires(level, ctx.getClickedPos());
            level.setBlock(ctx.getClickedPos(), without(state), 3);
            PowerShaftBlock.give(ctx, List.of(CEEItems.COPPER_WIRE.asStack(wires)));
            IWrenchable.playRemoveSound(level, ctx.getClickedPos());
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>();
        out.add(CEEItems.COPPER_WIRE.asStack(wires(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY), state)));
        if (state.getValue(PART) != 1) {
            out.add(state.getValue(TILTED) ? new ItemStack(ETBlocks.TILTED_SHAFT.get()) : AllBlocks.SHAFT.asStack());
        }

        return out;
    }

    static Component about(int wires, int length) {
        return Component.translatable(
            "create_engines_transmission.power_shaft.wires",
            wires,
            most(length),
            length,
            GeneratorMath.number(GeneratorMath.amps(wires) * length)
        );
    }

    /** An empty hand asks how many wires there are. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.displayClientMessage(about(wires(level, pos), pieces(level, pos).size()), true);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return CEEItems.COPPER_WIRE.asStack();
    }

    private BlockState turned(BlockState state, UnaryOperator<Direction> how) {
        int part = state.getValue(PART);
        Direction along = how.apply(Direction.fromAxisAndDirection(state.getValue(AXIS), AxisDirection.POSITIVE));
        return this.of(along.getAxis(), turn(looks(state), how), along.getAxisDirection() == AxisDirection.POSITIVE ? part : 2 - part, state.getValue(WIRES));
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
