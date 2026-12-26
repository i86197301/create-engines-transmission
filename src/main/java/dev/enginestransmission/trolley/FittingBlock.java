package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.devices.device.DevicesSavedData;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.foundation.block.IBE;
import dev.enginestransmission.desk.PixelSnap;
import dev.enginestransmission.registry.ETBlockEntities;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public abstract class FittingBlock extends HorizontalDirectionalBlock implements IBE<FittingBlockEntity>, LineCell {
    public static final FittingLayout.Cell MASTER = new FittingLayout.Cell(0, 0);
    /** The blocks of a fitting are being changed on purpose: one of them going does not take the others along. */
    static boolean changing;

    protected FittingBlock(Properties props) {
        super(props);
    }

    public abstract FittingLayout layout(BlockState state);

    public abstract FittingLayout.Cell cell(BlockState state);

    protected abstract BlockState at(BlockState state, FittingLayout.Cell cell);

    protected BlockState plain(BlockState state) {
        return state;
    }

    public int way(BlockState state) {
        return -1;
    }

    /** Whether all its blocks but the first are line parts even when it is not turned. */
    public boolean ofParts() {
        return false;
    }

    protected abstract List<BlockState> placements(BlockPlaceContext ctx);

    public abstract double safeSpeed(BlockState state);

    public abstract int length(BlockState state);

    /** What a click with the wrench tries, in order: a quarter turn, half a turn, a quarter back. */
    protected List<BlockState> wrenched(BlockState state) {
        List<BlockState> out = new ArrayList<>();

        for (Direction d = state.getValue(FACING).getClockWise(); d != state.getValue(FACING); d = d.getClockWise()) {
            out.add(state.setValue(FACING, d));
        }

        return out;
    }

    /** What the wrench does here: "turn" or "size". Ends the keys of its texts. */
    public String wrenchKey() {
        return "turn";
    }

    /** Said above the hotbar once the wrench has changed the fitting to this. */
    protected Component wrenchedText(Fitting f) {
        return f.degrees() != 0
            ? angleText(f)
            : Component.translatable(
                "create_engines_transmission.fitting.turned",
                Component.translatable("create_engines_transmission.fitting.side." + f.state().getValue(FACING).getSerializedName())
            );
    }

    public static Component angleText(Fitting f) {
        return Component.translatable("create_engines_transmission.fitting.angle", f.angle());
    }

    public Component sizeText(BlockState state) {
        return Component.translatable("create_engines_transmission.fitting.size", this.length(state), FittingBlockEntity.speed(this.safeSpeed(state)));
    }

    /** What goggles tell about it next to its shape. */
    protected Component goggleText(FittingBlockEntity be) {
        return this.sizeText(be.getBlockState());
    }

    /** Said when there is no room to put it. */
    public Component noRoom() {
        return Component.translatable("create_engines_transmission.fitting.no_room", this.length(this.defaultBlockState()));
    }

    /** What the item tells about its size and speed. */
    public List<Component> about() {
        BlockState s = this.defaultBlockState();
        return List.of(
            Component.translatable("create_engines_transmission.fitting.safe", FittingBlockEntity.speed(this.safeSpeed(s))).withStyle(ChatFormatting.AQUA),
            Component.translatable("create_engines_transmission.fitting.tooltip", this.length(s)).withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    protected abstract List<BlockState> shapes(BlockState state);

    public abstract String shapeKey(BlockState state);

    /** The fitting that this block of it belongs to. */
    @Nullable
    Fitting here(BlockGetter level, BlockPos pos, BlockState state) {
        FittingLayout.Cell c = this.cell(state);
        if (c.equals(MASTER)) {
            return new Fitting(pos.immutable(), state, level.getBlockEntity(pos) instanceof FittingBlockEntity be ? be.degrees() : 0);
        } else {
            Vec3i to = Frame.turn(new Vec3i(-c.x(), 0, -c.z()), Frame.turns(state.getValue(FACING)));
            return new Fitting(pos.offset(to), this.at(state, MASTER), 0);
        }
    }

    public static boolean fits(Level level, Fitting f, List<BlockPos> own) {
        for (BlockPos p : f.places()) {
            if (!own.contains(p) && (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p) || !level.getBlockState(p).canBeReplaced())) {
                return false;
            }
        }

        return true;
    }

    /** What would hang here if the item were put now, whether there is room for it or not. */
    public Fitting placement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        int on = this.goesOn(ctx.getLevel(), pos);
        List<Fitting> all = new ArrayList<>();

        for (BlockState s : this.placements(ctx)) {
            Fitting f = new Fitting(pos, s, 0);
            all.add(on < 0 ? f : f.facing(on));
        }

        for (Fitting f : all) {
            if (fits(ctx.getLevel(), f, List.of(pos))) {
                return f;
            }
        }

        return all.get(0);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Fitting f = this.placement(ctx);
        return fits(ctx.getLevel(), f, List.of(ctx.getClickedPos())) ? f.state() : null;
    }

    /** The angle at which a fitting put here carries on a slanting line whose end comes to this block; -1 = there is none. */
    private int goesOn(Level level, BlockPos pos) {
        FittingLayout.Contact first = this.layout(this.defaultBlockState()).contacts.get(0);
        if (first.cell().equals(MASTER) && first.z() == 16.0) {
            for (FittingBlockEntity be : FittingBlockEntity.all(level)) {
                Fitting f = be.fitting();
                if (Math.sqrt(f.master().distSqr(pos)) < f.layout().reach() + 2.0) {
                    for (FittingLayout.Rail r : f.layout().rails) {
                        List<Vec3> path = f.layout().path(r).stream().map(f.frame()::world).toList();

                        for (List<Vec3> to : List.of(path, path.reversed())) {
                            Vec3 end = to.getLast();
                            Vec3 way = end.subtract(to.get(to.size() - 2));
                            double angle = Math.toDegrees(Math.atan2(way.x, -way.z));
                            int whole = (int)Math.round(angle);
                            if (whole % 90 != 0 && Math.abs(angle - whole) < 0.01) {
                                Vec3 start = FittingLayout.turn(first.point(), whole).add(pos.getX(), pos.getY(), pos.getZ());
                                if (start.distanceToSqr(end) < 1.0E-4) {
                                    return Math.floorMod(whole, 360);
                                }
                            }
                        }
                    }
                }
            }
        }

        return -1;
    }

    /** Puts the blocks that are missing; false = there is no room for them. */
    boolean complete(Level level, Fitting f) {
        List<BlockPos> own = new ArrayList<>();

        for (FittingLayout.Cell c : f.layout().cells) {
            BlockPos p = f.place(c);
            if (f.stands(level, c) || level.getBlockEntity(p) instanceof LinePartBlockEntity be && be.stray()) {
                own.add(p);
            }
        }

        if (!fits(level, f, own)) {
            return false;
        }

        put(level, f);
        return true;
    }

    private static void put(Level level, Fitting f) {
        for (FittingLayout.Cell c : f.layout().cells) {
            BlockPos p = f.place(c);
            if (!f.stands(level, c) || c.equals(MASTER)) {
                level.setBlock(p, f.in(c), 3);
            }

            if (level.getBlockEntity(p) instanceof LinePartBlockEntity be) {
                be.point(f);
            } else if (level.getBlockEntity(p) instanceof FittingBlockEntity be) {
                be.turnTo(f.degrees());
            }
        }
    }

    static void clear(Level level, Fitting f) {
        changing = true;

        try {
            for (FittingLayout.Cell c : f.layout().cells) {
                if (f.stands(level, c)) {
                    level.setBlock(f.place(c), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        } finally {
            changing = false;
        }
    }

    private static boolean change(ServerLevel level, Fitting from, Fitting to) {
        List<BlockPos> old = new ArrayList<>();

        for (FittingLayout.Cell c : from.layout().cells) {
            if (from.stands(level, c)) {
                old.add(from.place(c));
            }
        }

        if (!fits(level, to, old)) {
            return false;
        }

        List<BlockPos> now = to.places();
        List<FittingBlock.Hook> hooks = unhook(level, from, to);
        changing = true;

        try {
            for (BlockPos p : old) {
                if (!now.contains(p)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
            }

            put(level, to);
        } finally {
            changing = false;
        }

        for (BlockPos p : now) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof LineCell c) {
                c.hang(level, p, s);
            }

            if (DevicesSavedData.load(level).getDevice(p) instanceof FittingDevice d) {
                d.again();
            }
        }

        InfrastructureSavedData sd = InfrastructureSavedData.load(level);

        for (FittingBlock.Hook h : hooks) {
            if (sd.getNodeData(h.a) != null && sd.getNodeData(h.b) != null) {
                sd.connect(h.a, h.b, h.wire);
            }
        }

        return true;
    }

    /** Takes the wires off the fitting's contacts and tells where to hook them again. */
    private static List<FittingBlock.Hook> unhook(ServerLevel level, Fitting from, Fitting to) {
        InfrastructureSavedData sd = InfrastructureSavedData.load(level);
        FittingLayout next = to.layout();
        Map<InWorldNode, FittingLayout.Contact> old = new HashMap<>();

        for (FittingLayout.Contact c : from.layout().contacts) {
            old.put(from.node(c), c);
        }

        Set<InWorldNodeConnection> wires = new LinkedHashSet<>();

        for (InWorldNode n : old.keySet()) {
            if (sd.getNodeData(n) != null) {
                // CEE moves a contact only if it knows where it was: turned to and fro by a degree, it would stay behind otherwise
                sd.getNodePosition(n);
                wires.addAll(sd.getConnections(n));
            }
        }

        List<FittingBlock.Hook> out = new ArrayList<>();

        for (InWorldNodeConnection w : wires) {
            InWorldNode[] ends = new InWorldNode[2];
            Vec3[] was = new Vec3[2];
            Vec3[] will = new Vec3[2];

            for (int i = 0; i < 2; i++) {
                InWorldNode n = i == 0 ? w.node1() : w.node2();
                was[i] = sd.getNodePosition(n);
                FittingLayout.Contact c = old.get(n);
                FittingLayout.Contact same = null;

                for (FittingLayout.Contact o : next.contacts) {
                    if (c != null && o.name().equals(c.name())) {
                        same = o;
                    }
                }

                ends[i] = c == null ? n : (same == null ? null : to.node(same));
                will[i] = c == null ? was[i] : (same == null ? null : to.frame().world(same.point()));
            }

            WireData data = sd.getConnectionData(w);
            double now = data != null && ends[0] != null && ends[1] != null && was[0] != null && was[1] != null ? will[0].distanceTo(will[1]) : 0.0;
            if (!(now < 0.1) && !(now > data.wireType().getMaxLength())) {
                sd.removeConnectionNoDrops(w);
                double length = data.length == 0.0 ? 0.0 : Math.max(0.1, data.length + now - was[0].distanceTo(was[1]));
                out.add(new FittingBlock.Hook(ends[0], ends[1], new WireData(data.wireType(), data.temperature(), data.attachments(), length)));
            } else {
                sd.removeAndDropConnection(w);
            }
        }

        return out;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return player.mayBuild() ? alter(level, pos, player, false) : InteractionResult.PASS;
    }

    /** A click on any block of a fitting, with the wrench or with an empty hand. With Ctrl held the wrench turns it by a degree. */
    static InteractionResult alter(Level level, BlockPos pos, @Nullable Player player, boolean wrench) {
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }

        if (wrench && player != null && PixelSnap.on(player)) {
            turn(level, pos, player, 1);
            return InteractionResult.SUCCESS;
        }

        Fitting now = standing(level, pos);
        if (now == null) {
            return InteractionResult.PASS;
        }

        FittingBlock b = now.block();
        List<BlockState> all = wrench ? b.wrenched(now.state()) : b.shapes(now.state());
        if (!wrench && player != null && player.isShiftKeyDown()) {
            Collections.reverse(all);
        }

        Component said = Component.translatable("create_engines_transmission.fitting.no_room_" + (wrench ? b.wrenchKey() : "kind"));

        for (BlockState s : all) {
            Fitting to = new Fitting(now.master(), s, now.degrees());
            if (change(sl, now, to)) {
                IWrenchable.playRotateSound(level, pos);
                said = wrench ? b.wrenchedText(to) : Component.translatable("create_engines_transmission.fitting." + b.shapeKey(s));
                break;
            }
        }

        if (player != null) {
            player.displayClientMessage(said, true);
        }

        return InteractionResult.SUCCESS;
    }

    /** Turns the fitting at this place clockwise by so many degrees, or by a few more if something is in the way just there. */
    public static void turn(Level level, BlockPos pos, Player player, int by) {
        Fitting now = level instanceof ServerLevel ? standing(level, pos) : null;
        if (now != null && by != 0) {
            Component said = Component.translatable("create_engines_transmission.fitting.no_room_turn");

            for (int i = 0; i < 90; i++) {
                Fitting to = now.facing(now.angle() + by + (by > 0 ? i : -i));
                if (change((ServerLevel)level, now, to)) {
                    IWrenchable.playRotateSound(level, pos);
                    said = angleText(to);
                    break;
                }
            }

            player.displayClientMessage(said, true);
        }
    }

    @Nullable
    private static Fitting standing(Level level, BlockPos pos) {
        Fitting f = Fitting.at(level, pos);
        return f == null ? null : f.real(level);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            Fitting f = new Fitting(pos, state, 0);
            int on = this.goesOn(level, pos);
            this.complete(level, on >= 0 && f.facing(on).state().equals(state) ? f.facing(on) : f);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return LineCell.shape(state, level, pos);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return this.cell(state).equals(MASTER) ? new ItemRequirement(ItemUseType.CONSUME, this.asItem()) : ItemRequirement.NONE;
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
    ) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, Builder params) {
        return List.of(new ItemStack(this));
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
        this.hang(level, pos, state);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        super.neighborChanged(state, level, pos, from, fromPos, moved);
        LineCell.look(state, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        LineCell.removed(state, level, pos, newState, moved);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return this.cell(state).equals(MASTER) ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public Class<FittingBlockEntity> getBlockEntityClass() {
        return FittingBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FittingBlockEntity> getBlockEntityType() {
        return ETBlockEntities.LINE_FITTING.get();
    }

    private record Hook(InWorldNode a, InWorldNode b, WireData wire) {
    }
}
