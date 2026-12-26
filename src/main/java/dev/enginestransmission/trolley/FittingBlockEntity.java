package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.util.Loaded;
import dev.ryanhcode.sable.companion.SableCompanion;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

public class FittingBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, TransformableBlockEntity {
    private static final Loaded<FittingBlockEntity> LOADED = new Loaded<>();
    private static final int CAB_TICKS = 40;
    private static final int LOCK_TICKS = 6;
    /** Far above the ids of real contacts. */
    private static final int BEND_NODES = 1000;
    private boolean loaded;
    private boolean whole;
    private boolean looked;
    private boolean signal;
    private int cabWay;
    private long cabUntil = -1000L;
    private long lockedUntil = -1000L;
    private float tongue = -1.0F;
    private float prevTongue;
    private List<Span> spans = List.of();
    @Nullable
    private Fitting spansOf;
    /** How far it is turned past its facing, clockwise. */
    private int degrees;
    @Nullable
    private Fitting shown;
    /** What a support hangs on. Only the client looks for it, as nothing but the picture depends on it. */
    @Nullable
    private LineAnchor anchor;
    private int anchorIn;

    public FittingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public static List<FittingBlockEntity> all(Level level) {
        return LOADED.in(level);
    }

    private FittingBlock block() {
        return (FittingBlock)this.getBlockState().getBlock();
    }

    public Fitting fitting() {
        return new Fitting(this.worldPosition, this.getBlockState(), this.degrees);
    }

    public int degrees() {
        return this.degrees;
    }

    void turnTo(int degrees) {
        if (degrees != this.degrees) {
            this.degrees = degrees;
            this.notifyUpdate();
        }
    }

    /** A mirrored fitting is turned as far to the other side. */
    @Override
    public void transform(BlockEntity be, StructureTransform transform) {
        if (transform.mirror != null && transform.mirror != Mirror.NONE) {
            this.turnTo(-this.degrees);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Degrees", this.degrees);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        tag.putInt("Degrees", this.degrees);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.degrees = Math.clamp(tag.getInt("Degrees"), -89, 89);
    }

    @Override
    public ModelData getModelData() {
        return this.fitting().model(this.worldPosition);
    }

    public double safeSpeed() {
        return this.block().safeSpeed(this.getBlockState());
    }

    public boolean isSwitch() {
        return this.block().way(this.getBlockState()) >= 0;
    }

    static void near(Level level, Vec3 c, double r, List<Span> out) {
        for (FittingBlockEntity be : all(level)) {
            double far = r + be.fitting().layout().reach();
            if (!(be.worldPosition.getCenter().distanceToSqr(c) > far * far) && SableCompanion.INSTANCE.getContaining(level, be.worldPosition) == null) {
                for (Span s : be.spans()) {
                    if (s.within(c, r)) {
                        out.add(s);
                    }
                }
            }
        }
    }

    public List<Span> spans() {
        Fitting now = this.fitting();
        if (now.equals(this.spansOf)) {
            return this.spans;
        }

        List<Span> out = new ArrayList<>();
        FittingLayout l = now.layout();
        int way = now.block().way(now.state());
        Frame f = now.frame();

        for (FittingLayout.Rail r : l.rails) {
            if (!r.bends().isEmpty()) {
                this.bent(r, now, out);
                continue;
            }

            FittingLayout.Contact from = l.contacts.get(r.from());
            FittingLayout.Contact to = l.contacts.get(r.to());
            InWorldNode start = now.node(from);
            InWorldNodeConnection wire = new InWorldNodeConnection(start, now.node(to));
            boolean turned = !wire.node1().equals(start);
            Vec3 a = f.world(from.point());
            Vec3 c = f.world(to.point());
            out.add(
                new Span(
                    wire,
                    turned ? c : a,
                    turned ? a : c,
                    0.0F,
                    new Span.Rail(
                        this.worldPosition,
                        r.way() < 0 ? null : start,
                        r.way(),
                        r.way() < 0 || r.way() == way,
                        turned ? 1.0 - r.dead1() : r.dead0(),
                        turned ? 1.0 - r.dead0() : r.dead1(),
                        null
                    )
                )
            );
        }

        this.spansOf = now;
        return this.spans = List.copyOf(out);
    }

    /** A bent wire is a row of straight pieces. The nodes between them exist only here: they tell the pieces apart. */
    private void bent(FittingLayout.Rail r, Fitting now, List<Span> out) {
        FittingLayout l = now.layout();
        Frame f = now.frame();
        List<Vec3> path = l.path(r);
        int last = path.size() - 1;
        InWorldNode[] ends = new InWorldNode[]{now.node(l.contacts.get(r.from())), now.node(l.contacts.get(r.to()))};
        InWorldNode was = ends[0];

        for (int i = 1; i <= last; i++) {
            InWorldNode next = i == last ? ends[1] : new InWorldNode(BEND_NODES * (1 + r.from()) + i, this.worldPosition);
            InWorldNodeConnection wire = new InWorldNodeConnection(was, next);
            boolean turned = !wire.node1().equals(was);
            Vec3 a = f.world(path.get(i - 1));
            Vec3 b = f.world(path.get(i));
            Span.Bend bend = new Span.Bend(r.from(), ends[2 * i - 1 < last ? 0 : 1]);
            out.add(
                new Span(
                    wire, turned ? b : a, turned ? a : b, 0.0F, new Span.Rail(this.worldPosition, null, r.way(), true, 0.0, 0.0, bend)
                )
            );
            was = next;
        }
    }

    @Nullable
    public LineAnchor anchor() {
        return this.anchor;
    }

    private void lookForAnchor() {
        if (this.anchorIn-- <= 0) {
            this.anchorIn = 20;
            LineAnchor now = LineAnchor.find(this.level, this.worldPosition, this.fitting().angle());
            if (!Objects.equals(now, this.anchor)) {
                this.anchor = now;
                this.invalidateRenderBoundingBox();
            }
        }
    }

    private boolean makeWhole() {
        for (BlockPos p : this.fitting().places()) {
            if (!this.level.isLoaded(p)) {
                return false;
            }
        }

        if (this.level instanceof ServerLevel sl) {
            this.block().hang(sl, this.worldPosition, this.getBlockState());
        }

        this.whole = this.block().complete(this.level, this.fitting());
        if (!this.whole) {
            this.level.destroyBlock(this.worldPosition, true);
        }

        return this.whole;
    }

    void look() {
        this.looked = false;
    }

    public float tongue(float partialTick) {
        return this.tongue < 0.0F ? (this.block().way(this.getBlockState()) == 1 ? 1.0F : 0.0F) : Mth.lerp(partialTick, this.prevTongue, this.tongue);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        AABB box = new AABB(this.worldPosition);

        for (BlockPos p : this.fitting().places()) {
            box = box.minmax(new AABB(p));
        }

        if (this.anchor != null) {
            Vec3 to = this.anchor.to().add(this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ());
            box = box.minmax(AABB.ofSize(to, 0.5, 2.0, 0.5));
        }

        return box;
    }

    void fromCab(int way) {
        if (this.isSwitch() && this.level.getGameTime() > this.lockedUntil) {
            this.cabWay = way;
            this.cabUntil = this.level.getGameTime() + 40L;
        }
    }

    void lock() {
        this.lockedUntil = this.level.getGameTime() + 6L;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null && this.getBlockState().getBlock() instanceof FittingBlock) {
            if (!this.loaded) {
                this.loaded = true;
                LOADED.add(this.level, this);
                this.lockedUntil = this.level.getGameTime() + 40L;
            }

            if (this.level.isClientSide) {
                if (!this.fitting().equals(this.shown)) {
                    this.shown = this.fitting();
                    this.anchorIn = 0;
                    this.invalidateRenderBoundingBox();
                    this.requestModelDataUpdate();
                    this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8);
                }

                if (this.block() instanceof SupportBlock) {
                    this.lookForAnchor();
                }

                float to = this.block().way(this.getBlockState()) == 1 ? 1.0F : 0.0F;
                this.prevTongue = this.tongue < 0.0F ? to : this.tongue;
                this.tongue = this.tongue < 0.0F ? to : Mth.approach(this.tongue, to, 0.2F);
            } else if ((this.whole || this.makeWhole()) && this.isSwitch()) {
                BlockState s = this.getBlockState();
                if (!this.looked) {
                    this.looked = true;
                    this.signal = false;

                    for (BlockPos p : this.fitting().places()) {
                        this.signal |= this.level.isLoaded(p) && this.level.hasNeighborSignal(p);
                    }
                }

                if (this.level.getGameTime() > this.lockedUntil) {
                    int want = this.level.getGameTime() <= this.cabUntil ? this.cabWay : s.getValue(SwitchBlock.KIND).way(this.signal);
                    if (want != this.block().way(s)) {
                        this.level.setBlockAndUpdate(this.worldPosition, s.setValue(SwitchBlock.RIGHT, want == 1));
                        this.level.playSound((Player)null, this.worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.5F);
                    }
                }
            }
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.gone();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.gone();
    }

    private void gone() {
        LOADED.remove(this.level, this);
        this.loaded = this.whole = this.looked = false;
    }

    public static MutableComponent speed(double v) {
        return Component.translatable("create_engines_transmission.fitting.speed", Math.round(v * 3.6));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));
        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable("create_engines_transmission.fitting." + this.block().shapeKey(this.getBlockState())))
                .withStyle(ChatFormatting.GRAY)
        );
        if (this.isSwitch()) {
            tooltip.add(
                Component.literal("    ")
                    .append(Component.translatable("create_engines_transmission.fitting.set", SwitchBlock.wayName(this.getBlockState())))
                    .withStyle(ChatFormatting.GREEN)
            );
        }

        tooltip.add(
            Component.literal("    ")
                .append(this.block().goggleText(this))
                .withStyle(ChatFormatting.AQUA)
        );
        tooltip.add(Component.literal("    ").append(FittingBlock.angleText(this.fitting())).withStyle(ChatFormatting.AQUA));
        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable("create_engines_transmission.fitting.change_" + this.block().wrenchKey()))
                .withStyle(ChatFormatting.DARK_GRAY)
        );
        tooltip.add(
            Component.literal("    ").append(Component.translatable("create_engines_transmission.fitting.change_angle")).withStyle(ChatFormatting.DARK_GRAY)
        );
        tooltip.add(
            Component.literal("    ")
                .append(Component.translatable("create_engines_transmission.fitting.change_angle_fast"))
                .withStyle(ChatFormatting.DARK_GRAY)
        );
        return true;
    }
}
