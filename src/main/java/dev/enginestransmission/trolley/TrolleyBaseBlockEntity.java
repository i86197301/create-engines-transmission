package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.device.ElectricalDeviceBlock;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.enginestransmission.ETConfig;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.util.Loaded;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class TrolleyBaseBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final double SLACK = 0.8;
    private static final double MOST_REEL = 3.0;
    private static final double REEL_GAIN = 0.025;
    private static final double WEARING_AMPS = 200.0;
    private static final double JUMPY = 0.7;
    private static final double JUMP = 1.2;
    private static final double CAB_REACH = 8.0;
    private static final double CAB_SECONDS = 0.7;
    private static final Loaded<TrolleyBaseBlockEntity> LOADED = new Loaded<>();
    public final TrolleyPole[] poles = new TrolleyPole[]{new TrolleyPole(0), new TrolleyPole(1)};
    private int plus;
    private boolean loaded;
    private double volts;
    private int sent;
    private ListTag sentTag;
    private double speed;
    @Nullable
    private Vec3 lastPlace;

    public TrolleyBaseBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public static List<TrolleyBaseBlockEntity> all(Level level) {
        return LOADED.in(level);
    }

    @Nullable
    public SubLevelAccess body() {
        return this.level == null ? null : SableCompanion.INSTANCE.getContaining(this.level, this.worldPosition);
    }

    public Frame frame() {
        SubLevelAccess body = this.body();
        return new Frame(this.worldPosition, this.turns(), body == null ? null : body.logicalPose());
    }

    public int turns() {
        return Frame.turns(this.getBlockState().getValue(TrolleyBaseBlock.FACING));
    }

    public boolean isPlus(int pole) {
        return this.plus == pole;
    }

    public void swapSigns() {
        this.plus = 1 - this.plus;
        this.setChanged();
        this.sendData();
    }

    public MutableComponent poleName(int pole) {
        return Component.translatable("create_engines_transmission.trolley.pole." + (pole == 0 ? "left" : "right"), this.isPlus(pole) ? "+" : "−");
    }

    public Component stateName(int pole) {
        return Component.translatable("create_engines_transmission.trolley.state." + this.poles[pole].state.name().toLowerCase(Locale.ROOT));
    }

    public BlockPos ropeBlock(TrolleyPole.Rope r) {
        return this.worldPosition.offset(Frame.turn(r.to, this.turns()));
    }

    @Nullable
    public Vec3 contactPoint(BlockPos at, int node) {
        if (this.level == null) {
            return null;
        } else {
            BlockState s = this.level.getBlockState(at);
            if (s.is(TrolleyRopeItem.ANCHORS) && s.getBlock() instanceof ElectricalDeviceBlock<?> db) {
                Vec3 p = db.getNodePosition(this.level, at, s, node);
                return p == null ? null : new Frame(this.worldPosition, this.turns(), null).own(p.add(at.getX(), at.getY(), at.getZ()));
            } else {
                return null;
            }
        }
    }

    public int ropeAt(BlockPos at, int node) {
        for (TrolleyPole p : this.poles) {
            if (p.rope != null && p.rope.node == node && this.ropeBlock(p.rope).equals(at)) {
                return p.index;
            }
        }

        return -1;
    }

    @Nullable
    public String ropeProblem(int pole, BlockPos at, int node) {
        TrolleyLimits lim = TrolleyLimits.get();
        TrolleyPole p = this.poles[pole];
        if (p.rope != null) {
            return "has_rope";
        }

        if (SableCompanion.INSTANCE.getContaining(this.level, at) != this.body()) {
            return "other_body";
        }

        Vec3 end = this.contactPoint(at, node);
        if (end == null) {
            return "no_contact";
        }

        for (TrolleyBaseBlockEntity be : all(this.level)) {
            if (be.ropeAt(at, node) >= 0) {
                return "taken";
            }
        }

        return reachProblem(p, end, lim);
    }

    @Nullable
    private static String reachProblem(TrolleyPole p, Vec3 end, TrolleyLimits lim) {
        double down = p.ring(0.0, 2.0, p.length(lim)).distanceTo(end);
        double up = p.ring(0.0, lim.pitch(), p.length(lim)).distanceTo(end);
        if (down > lim.rope()) {
            return "too_far";
        } else {
            return up - down < 1.0 ? "wrong_side" : null;
        }
    }

    public boolean attachRope(int pole, BlockPos at, int node) {
        if (this.ropeProblem(pole, at, node) != null) {
            return false;
        }

        this.tie(this.poles[pole], at, node);
        return true;
    }

    private void tie(TrolleyPole p, BlockPos at, int node) {
        p.rope = new TrolleyPole.Rope(Frame.turn(at.subtract(this.worldPosition), (4 - this.turns()) % 4), node, 0.0);
        p.rope.home = p.rope.end = this.contactPoint(at, node);
        p.rope.length = p.rope.set = p.tied(TrolleyLimits.get(), 0.8);
        p.reel = p.reelSpeed = 0.0;
        p.winding = false;
        this.setChanged();
        this.sendData();
    }

    public void removeRope(int pole) {
        this.poles[pole].rope = null;
        this.poles[pole].reel = this.poles[pole].reelSpeed = 0.0;
        this.poles[pole].winding = false;
        this.setChanged();
        this.sendData();
    }

    public int ropes() {
        int n = 0;

        for (TrolleyPole p : this.poles) {
            if (p.rope != null) {
                n++;
            }
        }

        return n;
    }

    @Nullable
    public static TrolleyRopeItem.Start heldBy(Player player) {
        for (TrolleyBaseBlockEntity be : all(player.level())) {
            for (TrolleyPole p : be.poles) {
                if (p.rope != null && p.rope.heldBy == player.getId()) {
                    return new TrolleyRopeItem.Start(be.worldPosition, p.index);
                }
            }
        }

        return null;
    }

    public boolean take(int pole, Player player) {
        TrolleyPole p = this.poles[pole];
        if (p.rope != null && !p.rope.inHand() && p.rope.home != null) {
            TrolleyRopeItem.Start other = heldBy(player);
            if (other != null && this.level.getBlockEntity(other.base()) instanceof TrolleyBaseBlockEntity be) {
                be.giveBack(other.pole());
            }

            p.rope.holder = player;
            p.rope.heldBy = player.getId();
            p.rope.end = hand(player, this.frame());
            p.reel = p.reelSpeed = 0.0;
            p.winding = false;
            p.aim = p.yaw;
            p.rope.length = p.rope.set = p.ropeSpan(TrolleyLimits.get()) + (p.state == TrolleyPole.State.ON ? 0.8 : 0.0);
            this.setChanged();
            this.sendData();
            return true;
        } else {
            return false;
        }
    }

    public void giveBack(int pole) {
        TrolleyPole p = this.poles[pole];
        if (p.rope != null && p.rope.inHand()) {
            this.tie(p, this.ropeBlock(p.rope), p.rope.node);
        }
    }

    @Nullable
    public String tieTo(int pole, BlockPos at, int node) {
        TrolleyPole p = this.poles[pole];
        TrolleyPole.Rope rope = p.rope;
        if (rope == null) {
            return "has_rope";
        }

        p.rope = null;
        String problem = this.ropeProblem(pole, at, node);
        p.rope = rope;
        if (problem == null) {
            this.tie(p, at, node);
        }

        return problem;
    }

    public void reel(int pole, double blocks) {
        TrolleyPole p = this.poles[pole];
        if (p.rope != null) {
            p.reel = Math.clamp((p.reel * blocks < 0.0 ? 0.0 : p.reel) + blocks, -3.0, 3.0);
        }
    }

    public void reelFar(int pole, double blocks) {
        if (this.poles[pole].rope != null) {
            this.poles[pole].reel = blocks;
        }
    }

    private static Vec3 hand(Player player, Frame f) {
        return f.own(player.getRopeHoldPosition(1.0F));
    }

    private void lead(TrolleyPole p, Frame f, TrolleyLimits lim) {
        Player player = p.rope.holder;
        if (player != null && !player.isRemoved() && player.isAlive() && !player.isSpectator() && player.level() == this.level) {
            double span = p.ropeSpan(lim);
            if (span > lim.rope() + 1.0) {
                this.giveBack(p.index);
                player.displayClientMessage(Component.translatable("create_engines_transmission.trolley.rope.slipped", this.poleName(p.index)), true);
            } else {
                p.aim = aim(p, player, f, lim);
                if (p.state == TrolleyPole.State.DOWN) {
                    p.rope.length = p.rope.set = span;
                }
            }
        } else {
            this.giveBack(p.index);
        }
    }

    private static float aim(TrolleyPole p, Player player, Frame f, TrolleyLimits lim) {
        Vec3 eye = f.own(player.getEyePosition()).subtract(p.pivot());
        Vec3 look = f.ownDirection(player.getViewVector(1.0F));
        double r = p.length(lim);
        double b = eye.dot(look);
        double q = b * b - eye.lengthSqr() + r * r;
        double best = Double.NaN;
        if (!(q < 0.0) || !(b > 0.0) && !(q < -2.0 * r * r)) {
            for (int i = -1; i <= 1; i += 2) {
                double s = q < 0.0 ? -b : -b + i * Math.sqrt(q);
                if (!(s < 0.0)) {
                    Vec3 at = eye.add(look.scale(s));
                    double yaw = Math.toDegrees(Math.atan2(at.x, at.z));
                    if (Double.isNaN(best) || Math.abs(yaw - p.yaw) < Math.abs(best - p.yaw)) {
                        best = yaw;
                    }
                }
            }

            return Double.isNaN(best) ? p.aim : (float)Math.clamp(best, -lim.yaw(), lim.yaw());
        } else {
            return p.aim;
        }
    }

    @Nullable
    public String addSection(int pole, int blocks) {
        TrolleyLimits lim = TrolleyLimits.get();
        TrolleyPole p = this.poles[pole];
        if (p.state != TrolleyPole.State.DOWN) {
            return "down_first";
        } else if (p.length(lim) + blocks > lim.longest() + 1.0E-6) {
            return "longest";
        } else {
            p.addSection(blocks);
            if (p.rope != null && p.rope.home != null && reachProblem(p, p.rope.home, lim) != null) {
                p.takeSection();
                return "rope_short";
            } else {
                this.resized(p, lim);
                return null;
            }
        }
    }

    @Nullable
    public String takeSection(int pole) {
        TrolleyLimits lim = TrolleyLimits.get();
        TrolleyPole p = this.poles[pole];
        if (p.sections() == 0) {
            return "no_sections";
        } else if (p.state != TrolleyPole.State.DOWN) {
            return "down_first";
        } else {
            int blocks = p.takeSection();
            if (p.rope != null && p.rope.home != null && reachProblem(p, p.rope.home, lim) != null) {
                p.addSection(blocks);
                return "rope_short";
            } else {
                this.resized(p, lim);
                return null;
            }
        }
    }

    @Nullable
    public String renewInsert(int pole) {
        TrolleyPole p = this.poles[pole];
        if (p.state != TrolleyPole.State.DOWN) {
            return "down_first";
        }

        if (p.wear < 0.02) {
            return "new";
        }

        p.wear = 0.0;
        this.setChanged();
        this.sendData();
        return null;
    }

    public int insertLeft(int pole) {
        return (int)Math.ceil((1.0 - this.poles[pole].wear) * 100.0);
    }

    public void keepWear(ItemStack stack) {
        if (this.insertLeft(0) != 100 || this.insertLeft(1) != 100) {
            CompoundTag t = new CompoundTag();
            t.putFloat("WornLeft", (float)this.poles[0].wear);
            t.putFloat("WornRight", (float)this.poles[1].wear);
            BlockItem.setBlockEntityData(stack, this.getType(), t);
        }
    }

    private void resized(TrolleyPole p, TrolleyLimits lim) {
        if (p.rope != null) {
            p.rope.length = p.rope.set = p.rope.inHand() ? p.ropeSpan(lim) : p.tied(lim, 0.8);
        }

        this.setChanged();
        this.sendData();
    }

    /** How many sections of this size both poles have. */
    public int sections(int blocks) {
        int n = 0;

        for (TrolleyPole p : this.poles) {
            for (int i = 0; i < p.sections(); i++) {
                n += p.section(i) == blocks ? 1 : 0;
            }
        }

        return n;
    }

    /** How many blocks the sections add to the longer pole. */
    private int added() {
        return Math.max(this.poles[0].added(), this.poles[1].added());
    }

    public Component lengthOf(int pole) {
        double n = this.poles[pole].length(TrolleyLimits.get());
        return Component.translatable(
            "create_engines_transmission.trolley.length",
            this.poleName(pole),
            n == Math.rint(n) ? String.valueOf((int)n) : String.format(Locale.ROOT, "%.1f", n)
        );
    }

    private void checkRopes(Frame f) {
        for (TrolleyPole p : this.poles) {
            if (p.rope != null) {
                BlockPos at = this.ropeBlock(p.rope);
                if (this.level.isLoaded(at)) {
                    Vec3 home = this.contactPoint(at, p.rope.node);
                    if (home != null) {
                        p.rope.home = home;
                        p.rope.missing = 0;
                    } else if (!this.level.isClientSide && ++p.rope.missing > 5) {
                        Vec3 w = f.world(p.ring(p.yaw, p.pitch, p.length(TrolleyLimits.get())));
                        Containers.dropItemStack(this.level, w.x, w.y, w.z, new ItemStack(ETItems.TROLLEY_ROPE.get()));
                        this.removeRope(p.index);
                        continue;
                    }
                }

                Player player = this.holder(p.rope);
                p.rope.end = player != null ? hand(player, f) : p.rope.home;
            }
        }
    }

    @Nullable
    public Player holder(TrolleyPole.Rope rope) {
        if (!rope.inHand()) {
            return null;
        } else {
            return rope.holder != null ? rope.holder : (this.level.getEntity(rope.heldBy) instanceof Player p ? p : null);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level != null) {
            if (!this.loaded) {
                this.loaded = true;
                LOADED.add(this.level, this);
            }

            for (TrolleyPole p : this.poles) {
                p.prevPitch = p.pitch;
                p.prevYaw = p.yaw;
            }

            TrolleyLimits lim = TrolleyLimits.get();
            Frame f = this.frame();
            this.checkRopes(f);
            if (this.level.isClientSide) {
                this.clientTick(f, lim);
            } else {
                this.serverTick((ServerLevel)this.level, f, lim);
            }
        }
    }

    private List<List<TrolleyPole.Contact>> contacts(Frame f, TrolleyLimits lim, List<Span> spans) {
        return List.of(this.poles[0].contacts(f, spans, lim), this.poles[1].contacts(f, spans, lim));
    }

    private List<Span> spans(Frame f, TrolleyLimits lim) {
        return this.near(f, this.longer(lim) + 1.0);
    }

    private List<Span> near(Frame f, double r) {
        return Span.near(this.level, f.world(new Vec3(0.5, 0.625, 0.5)), r, this.worldPosition, this.body());
    }

    private double longer(TrolleyLimits lim) {
        return lim.length() + this.added();
    }

    private void clientTick(Frame f, TrolleyLimits lim) {
        boolean on = this.poles[0].state == TrolleyPole.State.ON || this.poles[1].state == TrolleyPole.State.ON;
        List<Span> spans = on ? this.spans(f, lim) : List.of();

        for (TrolleyPole p : this.poles) {
            p.near = spans;
            if (p.state == TrolleyPole.State.ON) {
                List<TrolleyPole.Contact> now = p.contacts(f, spans, lim);
                TrolleyPole.Way way = p.contact == null ? null : TrolleyPole.follow(p.contact, now, spans);
                TrolleyPole.Contact c = way == null ? null : way.to();
                p.astray = c != null && !c.span().wire().equals(p.serverWire) ? p.astray + 1 : 0;
                if (p.astray > 8) {
                    c = null;
                }

                if (c == null) {
                    for (TrolleyPole.Contact k : now) {
                        if (k.span().wire().equals(p.serverWire) && (c == null || Math.abs(k.yaw() - p.yaw) < Math.abs(c.yaw() - p.yaw))) {
                            c = k;
                        }
                    }
                }

                if (c != null) {
                    if (way == null || c != way.to()) {
                        p.contact = null;
                    }

                    p.glideAt(c, lim);
                    p.drawn(f, lim);
                    this.sparks(p, f);
                    continue;
                }
            }

            p.touched = null;
            p.moveToSeenGoal(lim);
            p.drawn(f, lim);
        }
    }

    private void sparks(TrolleyPole p, Frame f) {
        Vec3 at = f.world(p.contact.own());
        Vec3 was = p.touched;
        p.touched = at;
        if (was != null && !(p.wear < 0.3) && !(Math.abs(p.amps) < 1.0) && !(at.distanceToSqr(was) < 1.0E-4)) {
            if (!(this.level.random.nextDouble() > p.wear * p.wear * 0.6)) {
                for (int i = 0; i < 3; i++) {
                    this.level
                        .addParticle(
                            ParticleTypes.ELECTRIC_SPARK,
                            at.x,
                            at.y,
                            at.z,
                            this.level.random.nextGaussian() * 0.1,
                            0.05 + this.level.random.nextDouble() * 0.1,
                            this.level.random.nextGaussian() * 0.1
                        );
                }
            }
        }
    }

    private void serverTick(ServerLevel sl, Frame f, TrolleyLimits lim) {
        boolean idle = true;

        for (TrolleyPole p : this.poles) {
            p.pulled = false;
            if (p.rope != null && p.rope.inHand()) {
                this.lead(p, f, lim);
            }

            if (p.rope != null && p.rope.end != null && (p.reel != 0.0 || p.reelSpeed != 0.0)) {
                this.reelRope(p, lim);
            }

            idle &= p.state == TrolleyPole.State.DOWN;
        }

        this.measureSpeed(f);
        List<Span> spans = idle ? List.of() : this.spans(f, lim);
        List<List<TrolleyPole.Contact>> now = this.contacts(f, lim, spans);

        for (TrolleyPole p : this.poles) {
            this.step(p, now, spans, f, lim);
            p.touch(sl, "TrolleyPole-" + this.worldPosition.toShortString() + "-" + p.index);
        }

        this.callSwitches(f, lim, spans);
        this.sync();
    }

    private void measureSpeed(Frame f) {
        Vec3 here = f.world(new Vec3(0.5, 0.5, 0.5));
        double v = this.lastPlace == null ? 0.0 : here.distanceTo(this.lastPlace) * 20.0;
        this.speed = v > 200.0 ? 0.0 : this.speed + (v - this.speed) * 0.3;
        this.lastPlace = here;
    }

    public double speed() {
        return this.speed;
    }

    private void callSwitches(Frame f, TrolleyLimits lim, List<Span> spans) {
        if (!spans.isEmpty() && this.level.getGameTime() % 2L == 0L) {
            int route = DeskBlockEntity.route(this.level, this.worldPosition);
            if (route != 0) {
                double reach = Math.max(8.0, this.speed * 0.7);
                List<Span> ahead = this.near(f, this.longer(lim) + 1.0 + reach);

                for (TrolleyPole p : this.poles) {
                    if (p.state == TrolleyPole.State.ON && p.contact != null) {
                        BlockPos at = TrolleyPole.switchAhead(p.contact, p.heading, ahead, reach);
                        if (at != null && this.level.getBlockEntity(at) instanceof FittingBlockEntity sw) {
                            sw.fromCab(route < 0 ? 0 : 1);
                        }
                    }
                }
            }
        }
    }

    private boolean thrownOff(List<BlockPos> into) {
        for (BlockPos at : into) {
            if (this.level.getBlockEntity(at) instanceof FittingBlockEntity be) {
                be.lock();
                if (this.level.random.nextDouble() < chance(this.speed, be.safeSpeed())) {
                    return true;
                }
            }
        }

        return false;
    }

    public static double chance(double speed, double safe) {
        return Math.clamp((speed / safe - 1.0) / ETConfig.CERTAIN_EXCESS.get(), 0.0, 1.0);
    }

    private void reelRope(TrolleyPole p, TrolleyLimits lim) {
        double was = p.rope.length;
        double fast = Math.max(ETConfig.ROPE_SPEED.get(), Math.min(Math.abs(p.reel), 3.0) / 12.0);
        double min = Math.min(p.shortest(lim), p.ring(p.yaw, 2.0, p.length(lim)).distanceTo(p.rope.end));
        double max = p.state == TrolleyPole.State.ON ? Math.min(Math.max(lim.rope(), p.ropeSpan(lim) + 0.8), p.ropeSpan(lim) + 4.0) : p.longest(lim);
        p.reelSpeed = TrolleyPole.soft(p.reelSpeed, p.reel, 0.0, fast, 0.025);
        double part = p.reelSpeed;
        p.rope.length = p.rope.set = Math.clamp(was + part, Math.min(was, min), Math.max(was, Math.max(min, max)));
        if (p.rope.length != was) {
            this.setChanged();
        }

        p.pulled = part < 0.0;
        if (part > 0.0) {
            p.winding = false;
        } else if (p.rope.length < min + 0.05) {
            p.winding = true;
        }

        p.reel -= part;
        if (Math.abs(p.reel) < 1.0E-6 || Math.abs(p.rope.length - was - part) > 1.0E-6) {
            p.reel = p.reelSpeed = 0.0;
        }
    }

    private void goal(TrolleyPole p, double pitch, double yaw) {
        p.goalPitch = (float)pitch;
        p.goalYaw = (float)yaw;
    }

    private void set(TrolleyPole p, TrolleyPole.State s, Frame f, TrolleyLimits lim) {
        if (p.state != s) {
            TrolleyPole.State was = p.state;
            p.state = s;
            if (s != TrolleyPole.State.ON) {
                p.contact = null;
            }

            if (p.rope != null) {
                p.rope.set = p.rope.length;
            }

            this.setChanged();
            Vec3 w = f.world(p.point(p.yaw, p.pitch, p.length(lim)));
            if (s == TrolleyPole.State.ON || was == TrolleyPole.State.ON) {
                ((ServerLevel)this.level)
                    .sendParticles(ParticleTypes.ELECTRIC_SPARK, w.x, w.y, w.z, s == TrolleyPole.State.LOST ? 14 : 5, 0.05, 0.05, 0.05, 0.15);
                this.sound(w, s == TrolleyPole.State.LOST ? SoundEvents.CHAIN_BREAK : SoundEvents.CHAIN_HIT, s == TrolleyPole.State.LOST ? 1.0F : 0.6F);
            } else if (s == TrolleyPole.State.DOWN) {
                this.sound(w, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4F);
            } else if (was == TrolleyPole.State.DOWN) {
                this.sound(w, SoundEvents.IRON_TRAPDOOR_OPEN, 0.4F);
            }
        }
    }

    private void sound(Vec3 at, SoundEvent s, float volume) {
        this.level.playSound(null, at.x, at.y, at.z, s, SoundSource.BLOCKS, volume, 1.1F);
    }

    private void step(TrolleyPole p, List<List<TrolleyPole.Contact>> now, List<Span> spans, Frame f, TrolleyLimits lim) {
        List<TrolleyPole.Contact> mine = now.get(p.index);
        float down = 2.0F;
        float limit = p.ropeLimit(p.yaw, lim);
        boolean inHand = p.rope != null && p.rope.inHand();
        boolean pulledDown = inHand ? p.winding : p.rope != null && limit < down + 0.5F;
        switch (p.state) {
            case DOWN:
                this.goal(p, down, 0.0);
                p.winding = false;
                if (p.rope != null && p.rope.end != null && (inHand ? p.rope.length > p.ropeSpan(lim) + 0.02 : limit > down + 1.5F)) {
                    this.set(p, TrolleyPole.State.UP, f, lim);
                }
                break;
            case UP:
                TrolleyPole.Contact w = pulledDown ? null : (inHand ? p.led(mine, lim) : this.choose(p, now));
                float free = inHand ? p.yawInReach(p.aim, lim) : 0.0F;
                if (pulledDown) {
                    this.goal(p, down, 0.0);
                    if (p.pitch < down + 0.3F && Math.abs(p.yaw) < 1.0F) {
                        this.set(p, TrolleyPole.State.DOWN, f, lim);
                    }
                } else if (w != null && (!inHand || !(Math.abs(p.yawInReach(w.yaw(), lim) - w.yaw()) > 0.5))) {
                    if (p.pitch > w.pitch() + 4.0F) {
                        p.missPitch = w.pitch();
                        this.set(p, TrolleyPole.State.LOST, f, lim);
                    } else {
                        this.goal(p, Math.min(limit, w.pitch()), w.yaw());
                        if (limit > w.pitch() - 0.2F && Math.abs(p.pitch - w.pitch()) < 1.0F && Math.abs(p.yaw - w.yaw()) < 1.5) {
                            p.at(w);
                            p.contact = w;
                            p.touched = null;
                            p.heading = 0;
                            p.reel = Math.min(p.reel, 0.0);
                            p.reelSpeed = Math.min(p.reelSpeed, 0.0);
                            this.set(p, TrolleyPole.State.ON, f, lim);
                        }
                    }
                } else {
                    this.goal(p, limit, free);
                }
                break;
            case ON:
                TrolleyPole.Way way = p.contact == null ? null : TrolleyPole.follow(p.contact, mine, spans);
                TrolleyPole.Contact wx = p.contact == null ? remembered(p, mine) : (way == null ? null : way.to());
                if (wx == null && p.contact == null && ++p.waiting < 40) {
                    return;
                }

                if (wx == null) {
                    p.missPitch = p.pitch;
                    this.set(p, TrolleyPole.State.LOST, f, lim);
                } else if (way != null && this.thrownOff(way.into())) {
                    p.missPitch = wx.pitch();
                    if (p.rope != null) {
                        p.rope.length = Math.max(p.rope.length, p.ropeSpan(lim) + 1.2);
                    }

                    this.set(p, TrolleyPole.State.LOST, f, lim);
                } else {
                    if (p.pulled && limit < wx.pitch() - 0.3F) {
                        this.set(p, TrolleyPole.State.UP, f, lim);
                        this.goal(p, limit, wx.yaw());
                        break;
                    }

                    this.slide(p, way, wx, f);
                    p.at(wx);
                    this.grind(p, f.world(wx.own()));
                    if (p.rope != null && !p.pulled) {
                        p.rope.length = Math.max(p.rope.set, p.ropeSpan(lim) + 0.1);
                    }

                    return;
                }
                break;
            case LOST:
                float wire = p.missPitch;

                for (TrolleyPole.Contact c : mine) {
                    if (!inHand || Math.abs(c.yaw() - p.yaw) < 12.0F) {
                        wire = Math.min(wire, c.pitch());
                    }
                }

                this.goal(p, limit, inHand ? p.yawInReach(p.aim, lim) : p.yaw * 0.9);
                if (pulledDown || p.rope != null && p.pitch < wire - 3.0F) {
                    this.set(p, TrolleyPole.State.UP, f, lim);
                }
        }

        p.moveToGoal(lim);
    }

    private void slide(TrolleyPole p, @Nullable TrolleyPole.Way way, TrolleyPole.Contact to, Frame f) {
        TrolleyPole.Contact from = p.contact;
        p.contact = to;
        if (way != null && way.from() >= 0) {
            p.heading = way.from() == 0 ? 1 : -1;
        } else if (from != null && Math.abs(to.t() - from.t()) * to.span().a().distanceTo(to.span().b()) > 0.001) {
            p.heading = to.t() > from.t() ? 1 : -1;
        }

        if (to.span().rail() != null) {
            if (this.level.getBlockEntity(to.span().rail().fitting()) instanceof FittingBlockEntity be) {
                be.lock();
            }

            if (to.span().rail().dead(to.t()) && Math.abs(p.amps) > 1.0) {
                Vec3 w = f.world(to.own());
                ((ServerLevel)this.level).sendParticles(ParticleTypes.ELECTRIC_SPARK, w.x, w.y, w.z, 6, 0.04, 0.04, 0.04, 0.1);
            }
        }
    }

    private void grind(TrolleyPole p, Vec3 at) {
        double life = ETConfig.INSERT_LIFE.get();
        double way = p.touched == null ? 0.0 : at.distanceTo(p.touched);
        p.touched = at;
        if (p.gap > 0) {
            p.gap--;
        }

        if (!(life <= 0.0) && !(way > 10.0)) {
            p.wear = Math.min(1.0, p.wear + way / life * (1.0 + Math.abs(p.amps) / 200.0));
            if (way > 0.0 && this.level.getGameTime() % 40L == 0L) {
                this.setChanged();
            }

            if (!(p.wear <= 0.7) && !(way < 0.02) && p.gap <= 0 && !(this.level.random.nextDouble() > (p.wear - 0.7) / 0.30000000000000004 * 0.2)) {
                p.gap = 1 + this.level.random.nextInt(3);
                if (Math.abs(p.amps) > 1.0) {
                    ((ServerLevel)this.level).sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 5, 0.04, 0.04, 0.04, 0.12);
                }
            }
        }
    }

    @Nullable
    private static TrolleyPole.Contact remembered(TrolleyPole p, List<TrolleyPole.Contact> mine) {
        TrolleyPole.Contact best = null;

        for (TrolleyPole.Contact c : mine) {
            if (Math.abs(c.yaw() - p.yaw) + Math.abs(c.pitch() - p.pitch) < 12.0F
                && (best == null || c.span().wire().equals(p.serverWire) && !best.span().wire().equals(p.serverWire))) {
                best = c;
            }
        }

        return best;
    }

    @Nullable
    private TrolleyPole.Contact choose(TrolleyPole p, List<List<TrolleyPole.Contact>> now) {
        List<TrolleyPole.Contact> mine = now.get(p.index);
        TrolleyPole other = this.poles[1 - p.index];
        List<TrolleyPole.Contact> theirs = other.state == TrolleyPole.State.ON && other.contact != null ? List.of(other.contact) : now.get(1 - p.index);
        TrolleyPole.Contact best = null;
        double least = Double.MAX_VALUE;

        for (TrolleyPole.Contact a : mine) {
            for (TrolleyPole.Contact b : theirs) {
                if (!a.span().wire().equals(b.span().wire())) {
                    double gap = p.index == 0 ? b.own().x - a.own().x : a.own().x - b.own().x;
                    if (!(gap < 0.15)) {
                        double cost = off(p, a) + off(other, b) + Math.max(0.0, gap - 1.25);
                        if (cost < least) {
                            least = cost;
                            best = a;
                        }
                    }
                }
            }
        }

        if (best != null) {
            return best;
        }

        for (TrolleyPole.Contact a : mine) {
            if (!(off(p, a) >= least)) {
                boolean taken = false;

                for (TrolleyPole.Contact b : theirs) {
                    boolean same = a.span().wire().equals(b.span().wire()) || a.own().distanceTo(b.own()) < 0.15;
                    if (same && other.state != TrolleyPole.State.DOWN && other.state != TrolleyPole.State.LOST) {
                        double mineOff = off(p, a);
                        double itsOff = off(other, b);
                        taken |= other.state == TrolleyPole.State.ON || itsOff < mineOff - 0.001 || itsOff < mineOff + 0.001 && p.index == 1;
                    }
                }

                if (!taken) {
                    least = off(p, a);
                    best = a;
                }
            }
        }

        return best;
    }

    private static double off(TrolleyPole p, TrolleyPole.Contact c) {
        return Math.abs(c.own().x - p.pivot().x);
    }

    void measured(double volts, double left, double right) {
        this.volts = volts;
        this.poles[0].amps = left;
        this.poles[1].amps = right;
    }

    public double volts() {
        return this.volts;
    }

    public boolean bothOn() {
        return this.poles[0].state == TrolleyPole.State.ON && this.poles[1].state == TrolleyPole.State.ON;
    }

    private void sync() {
        if (this.level.getGameTime() % 2L == 0L) {
            int now = Objects.hash(
                this.plus,
                Math.round(this.volts),
                Math.round(this.poles[0].amps * 2.0),
                Math.round(this.poles[1].amps * 2.0),
                Math.round(this.poles[0].before() * 2.0),
                Math.round(this.poles[0].after() * 2.0),
                Math.round(this.poles[1].before() * 2.0),
                Math.round(this.poles[1].after() * 2.0),
                this.insertLeft(0),
                this.insertLeft(1)
            );
            boolean slow = now != this.sent && this.level.getGameTime() % 10L == 0L;
            ListTag t = new ListTag();

            for (TrolleyPole p : this.poles) {
                CompoundTag c = new CompoundTag();
                c.putByte("s", (byte)p.state.ordinal());
                if (p.state == TrolleyPole.State.ON) {
                    c.putInt("w", p.contact == null ? 0 : p.contact.span().wire().hashCode());
                } else {
                    c.putInt("p", Math.round(p.goalPitch * 8.0F));
                    c.putInt("y", Math.round(p.goalYaw * 8.0F));
                }

                if (p.rope != null) {
                    c.putInt("r", (int)Math.round(p.rope.length * 50.0));
                }

                t.add(c);
            }

            if (slow || !t.equals(this.sentTag)) {
                this.sent = now;
                this.sentTag = t;
                this.sendData();
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putByte("Plus", (byte)this.plus);
        ListTag l = new ListTag();

        for (TrolleyPole p : this.poles) {
            l.add(p.write(clientPacket, 0.8));
        }

        tag.put("Poles", l);
        if (clientPacket) {
            tag.putFloat("Volts", (float)this.volts);
        }
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.plus = tag.getByte("Plus") == 1 ? 1 : 0;
        ListTag l = tag.getList("Poles", 10);
        int was = this.added();

        for (int i = 0; i < this.poles.length && i < l.size(); i++) {
            this.poles[i].read(l.getCompound(i), clientPacket, !this.loaded);
        }

        if (tag.contains("WornLeft")) {
            this.poles[0].wear = Math.clamp(tag.getFloat("WornLeft"), 0.0F, 1.0F);
        }

        if (tag.contains("WornRight")) {
            this.poles[1].wear = Math.clamp(tag.getFloat("WornRight"), 0.0F, 1.0F);
        }

        if (this.added() != was) {
            this.invalidateRenderBoundingBox();
        }

        if (clientPacket) {
            this.volts = tag.getFloat("Volts");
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
        if (this.level instanceof ServerLevel sl) {
            for (TrolleyPole p : this.poles) {
                p.letGo(sl);
            }
        }

        LOADED.remove(this.level, this);
        this.loaded = false;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().inflate(9 + 2 * this.added());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(this.getBlockState().getBlock().getName()));

        for (TrolleyPole p : this.poles) {
            boolean on = p.state == TrolleyPole.State.ON;
            tooltip.add(
                Component.literal("    ")
                    .append(this.poleName(p.index))
                    .append(": ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(
                        this.stateName(p.index)
                            .copy()
                            .withStyle(on ? ChatFormatting.GREEN : (p.state == TrolleyPole.State.LOST ? ChatFormatting.RED : ChatFormatting.YELLOW))
                    )
            );
            if (p.sections() > 0) {
                tooltip.add(
                    Component.literal("      ")
                        .append(Component.translatable("create_engines_transmission.trolley.sections", (int)Math.round(p.length(TrolleyLimits.get()))))
                        .withStyle(ChatFormatting.DARK_GRAY)
                );
            }

            if (p.rope == null) {
                tooltip.add(
                    Component.literal("      ")
                        .append(Component.translatable("create_engines_transmission.trolley.no_rope"))
                        .withStyle(ChatFormatting.DARK_GRAY)
                );
            }

            int left = this.insertLeft(p.index);
            tooltip.add(
                Component.literal("      ")
                    .append(Component.translatable("create_engines_transmission.trolley.insert.left", left))
                    .withStyle(left <= 30.0 ? ChatFormatting.RED : (left < 60 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY))
            );
        }

        if (this.bothOn()) {
            tooltip.add(
                Component.literal("    ")
                    .append(
                        Component.translatable(
                            "create_engines_transmission.trolley.power",
                            Math.round(Math.abs(this.volts)),
                            String.format(Locale.ROOT, "%.1f", Math.abs(this.poles[0].amps))
                        )
                    )
                    .withStyle(ChatFormatting.AQUA)
            );
            if (this.volts < -1.0) {
                tooltip.add(
                    Component.literal("    ").append(Component.translatable("create_engines_transmission.trolley.reversed")).withStyle(ChatFormatting.GOLD)
                );
            }
        }

        return true;
    }
}
