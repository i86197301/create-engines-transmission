package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import dev.enginestransmission.registry.ETBlocks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** A fitting as it hangs: its first block, what stands there, and how many degrees it is turned clockwise past its facing. */
public record Fitting(BlockPos master, BlockState state, int degrees) {
    public static final ModelProperty<Fitting.Piece> PIECE = new ModelProperty<>();

    /** The fitting that has a block here; null = none, or its data is not here yet. */
    @Nullable
    public static Fitting at(BlockGetter level, BlockPos pos) {
        return at(level, pos, level.getBlockState(pos));
    }

    @Nullable
    public static Fitting at(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof FittingBlock b) {
            return b.here(level, pos, state);
        } else {
            return state.getBlock() instanceof LinePartBlock && level.getBlockEntity(pos) instanceof LinePartBlockEntity be ? be.fitting() : null;
        }
    }

    public FittingBlock block() {
        return (FittingBlock)this.state.getBlock();
    }

    public FittingLayout layout() {
        return this.block().layout(this.state).turned(this.degrees);
    }

    private int turns() {
        return Frame.turns(this.state.getValue(FittingBlock.FACING));
    }

    /** Where it looks: degrees clockwise from the north, 0 to 359. */
    public int angle() {
        return Math.floorMod(this.turns() * 90 + this.degrees, 360);
    }

    public Fitting facing(int angle) {
        Direction d = Direction.from2DDataValue((Math.floorMod(angle, 360) / 90 + 2) % 4);
        return new Fitting(this.master, this.state.setValue(FittingBlock.FACING, d), Math.floorMod(angle, 90));
    }

    /** Whether all its blocks but the first are line parts, and not blocks of its own kind with models of their own. */
    public boolean ofParts() {
        return this.degrees != 0 || this.block().ofParts();
    }

    /** What has to stand in a cell. */
    public BlockState in(FittingLayout.Cell cell) {
        return cell.equals(FittingBlock.MASTER) ? this.state : (this.ofParts() ? ETBlocks.LINE_PART.get().defaultBlockState() : this.block().at(this.state, cell));
    }

    public Frame frame() {
        return new Frame(this.master, this.turns(), null);
    }

    public BlockPos place(FittingLayout.Cell cell) {
        return this.master.offset(Frame.turn(new Vec3i(cell.x(), 0, cell.z()), this.turns()));
    }

    public FittingLayout.Cell cell(BlockPos pos) {
        Vec3i v = Frame.turn(pos.subtract(this.master), (4 - this.turns()) % 4);
        return new FittingLayout.Cell(v.getX(), v.getZ());
    }

    public List<BlockPos> places() {
        List<BlockPos> out = new ArrayList<>();

        for (FittingLayout.Cell c : this.layout().cells) {
            out.add(this.place(c));
        }

        return out;
    }

    public InWorldNode node(FittingLayout.Contact c) {
        return new InWorldNode(c.id(), this.place(c.cell()));
    }

    public List<FittingLayout.Contact> contacts(BlockPos pos) {
        return this.layout().contacts(this.cell(pos));
    }

    /** The contacts of one of its blocks, from the corner of that block. */
    public Map<Integer, Vec3> nodes(BlockPos pos) {
        Map<Integer, Vec3> out = new LinkedHashMap<>();
        Frame f = new Frame(BlockPos.ZERO, this.turns(), null);

        for (FittingLayout.Contact c : this.contacts(pos)) {
            out.put(c.id(), f.block(c.point().subtract(c.cell().x(), 0.0, c.cell().z())));
        }

        return out;
    }

    VoxelShape shape(BlockPos pos) {
        return this.layout().shape(this.cell(pos), this.turns());
    }

    /** Whether the block at this place belongs to it. */
    boolean stands(Level level, FittingLayout.Cell cell) {
        BlockPos p = this.place(cell);
        BlockState there = level.getBlockState(p);
        BlockState should = this.in(cell);
        if (should.getBlock() instanceof LinePartBlock) {
            return level.getBlockEntity(p) instanceof LinePartBlockEntity be && be.fitting() != null && be.fitting().master.equals(this.master);
        } else {
            return there.is(this.block()) && this.block().plain(there).equals(this.block().plain(should));
        }
    }

    /** The fitting itself, if this is only what one of its blocks remembers; null = it is gone. */
    @Nullable
    public Fitting real(BlockGetter level) {
        Fitting f = level instanceof Level l && !l.isLoaded(this.master) ? null : at(level, this.master);
        return f != null && f.master.equals(this.master) && f.block() == this.block() ? f : null;
    }

    /** Whether the fitting that hangs there now still has a block at this place. */
    boolean owns(BlockGetter level, BlockPos pos) {
        Fitting f = this.real(level);
        return f != null && f.ofParts() && f.layout().cells.contains(f.cell(pos));
    }

    /** What the model of its block at this place needs to know. */
    ModelData model(BlockPos pos) {
        BlockPos to = pos.subtract(this.master);
        return this.ofParts()
            ? ModelData.of(PIECE, new Fitting.Piece(this.block().plain(this.state), this.degrees, new FittingLayout.Cell(to.getX(), to.getZ())))
            : ModelData.EMPTY;
    }

    /** One block of a fitting: so far to the east and the south of the first one. */
    public record Piece(BlockState state, int degrees, FittingLayout.Cell to) {
        public Fitting fitting() {
            return new Fitting(BlockPos.ZERO, this.state, this.degrees);
        }
    }
}
