package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.nodes.AttachedNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.Node;
import com.george_vi.electroenergetics.simulation.SimulationResults;
import com.george_vi.electroenergetics.simulation.electrical_properties.ElectricalProperties;
import com.george_vi.electroenergetics.simulation.infrastructure.ConnectionEntry;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireSimulationState;
import com.george_vi.electroenergetics.simulation.infrastructure.WireSimulationState.WireCutHandle;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class TrolleyPole {
    public static final double PIVOT_X = 0.28;
    public static final double PIVOT_Y = 0.625;
    public static final float DOWN_PITCH = 2.0F;
    static final double LOOSE = 4.0;
    public static final double RING = 0.4;
    private static final double PITCH_SPEED = 3.0;
    private static final double YAW_SPEED = 3.5;
    private static final double END_SPEED = 0.32;
    private static final double GATHER = 8.0;
    private static final float FILTER = 0.35F;
    private static final double NEW = 0.01;
    private static final double WORN = 1.0;
    private static final double GAP = 60.0;
    private static final double CATCH = 0.45;
    public final int index;
    /** The sections put on, from the base outwards: how many blocks each of them adds. */
    private final ByteArrayList sections = new ByteArrayList();
    public TrolleyPole.State state = TrolleyPole.State.DOWN;
    public float pitch = 2.0F;
    public float yaw;
    public float prevPitch = 2.0F;
    public float prevYaw;
    public float goalPitch = 2.0F;
    public float goalYaw;
    private double pitchSpeed;
    private double yawSpeed;
    private float lastPitch = 2.0F;
    private float lastYaw;
    public float offPitch;
    public float offYaw;
    public float prevOffPitch;
    public float prevOffYaw;
    public Vec3 along = new Vec3(0.0, 0.0, 1.0);
    public Vec3 prevAlong = this.along;
    public double wear;
    @Nullable
    Vec3 touched;
    int gap;
    @Nullable
    public TrolleyPole.Contact contact;
    int heading;
    public float missPitch;
    @Nullable
    public TrolleyPole.Rope rope;
    @Nullable
    InWorldNodeConnection serverWire;
    public List<Span> near = List.of();
    double reel;
    double reelSpeed;
    boolean pulled;
    boolean winding;
    float aim;
    int waiting;
    int astray;
    double amps;
    /** Whether the pole stands on a plain wire and so splits its current in two. */
    private boolean splits;
    private double before;
    private double after;
    private double splitAt;
    @Nullable
    private WireCutHandle handle;
    @Nullable
    private Node node;
    @Nullable
    private InWorldNodeConnection cutOn;
    private double cutAt;

    TrolleyPole(int index) {
        this.index = index;
    }

    public double length(TrolleyLimits lim) {
        return lim.length() + this.added();
    }

    /** How many blocks all the sections add. */
    public int added() {
        int sum = 0;

        for (int i = 0; i < this.sections.size(); i++) {
            sum += this.sections.getByte(i);
        }

        return sum;
    }

    public int sections() {
        return this.sections.size();
    }

    /** How many blocks the section at this place adds. */
    public int section(int i) {
        return this.sections.getByte(i);
    }

    void addSection(int blocks) {
        this.sections.add((byte)blocks);
    }

    int takeSection() {
        return this.sections.removeByte(this.sections.size() - 1);
    }

    public Vec3 pivot() {
        return new Vec3(0.5 + (this.index == 0 ? -0.28 : 0.28), 0.625, 0.5);
    }

    public Vec3 point(double yaw, double pitch, double r) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return this.pivot().add(r * Math.sin(y) * Math.cos(p), r * Math.sin(p), r * Math.cos(y) * Math.cos(p));
    }

    public Vec3 ring(double yaw, double pitch, double length) {
        return this.point(yaw, pitch, length - 0.4);
    }

    public List<TrolleyPole.Contact> contacts(Frame f, List<Span> spans, TrolleyLimits lim) {
        List<TrolleyPole.Contact> out = new ArrayList<>();
        Vec3 pivot = this.pivot();
        Vec3 c = f.world(pivot);

        for (Span s : spans) {
            s.crossings(c, this.length(lim), t -> {
                Vec3 own = f.own(s.at(t));
                Vec3 d = own.subtract(pivot);
                double r = d.length();
                if (!(r < 0.001)) {
                    float pitch = (float)Math.toDegrees(Math.asin(Mth.clamp(d.y / r, -1.0, 1.0)));
                    float yaw = (float)Math.toDegrees(Math.atan2(d.x, d.z));
                    if (!(pitch < 5.0F) && !(pitch > lim.pitch()) && !(Math.abs(yaw) > lim.yaw())) {
                        out.add(new TrolleyPole.Contact(s, t, own, yaw, pitch));
                    }
                }
            });
        }

        return out;
    }

    @Nullable
    public static TrolleyPole.Way follow(TrolleyPole.Contact last, List<TrolleyPole.Contact> now, List<Span> spans) {
        TrolleyPole.Way[] best = new TrolleyPole.Way[1];
        double[] least = new double[]{2.0};
        look(last, now, spans, last.span, -1, 0, List.of(), best, least);

        for (int i = 0; i < 2; i++) {
            onward(last, now, spans, last.span, i, 0, List.of(), best, least);
        }

        if (best[0] == null && last.span.rail() == null) {
            least[0] = 0.4;

            for (TrolleyPole.Contact c : now) {
                double d = c.own.distanceTo(last.own);
                if (c.span.rail() == null && !(d >= least[0])) {
                    least[0] = d;
                    best[0] = new TrolleyPole.Way(c, c.t < 0.5 ? 0 : 1, List.of());
                }
            }

            return best[0];
        } else {
            return best[0];
        }
    }

    private static void look(
        TrolleyPole.Contact last,
        List<TrolleyPole.Contact> now,
        List<Span> spans,
        Span s,
        int from,
        int joints,
        List<BlockPos> into,
        TrolleyPole.Way[] best,
        double[] least
    ) {
        for (TrolleyPole.Contact c : now) {
            if (c.span.wire().equals(s.wire())) {
                double d = c.own.distanceTo(last.own) + 0.05 * joints;
                if (!(d >= least[0])) {
                    least[0] = d;
                    best[0] = new TrolleyPole.Way(c, from, into);
                }
            }
        }
    }

    private static void onward(
        TrolleyPole.Contact last,
        List<TrolleyPole.Contact> now,
        List<Span> spans,
        Span s,
        int end,
        int joints,
        List<BlockPos> into,
        TrolleyPole.Way[] best,
        double[] least
    ) {
        if (joints < 4) {
            for (Span o : spans) {
                int k = o.wire().equals(s.wire()) ? -1 : s.meets(end, o);
                if (k >= 0 && o.open(k, s)) {
                    List<BlockPos> then = into;
                    if (o.rail() != null && !o.inOneFittingWith(s)) {
                        then = new ArrayList<>(into);
                        then.add(o.rail().fitting());
                    }

                    look(last, now, spans, o, k, joints + 1, then, best, least);
                    onward(last, now, spans, o, 1 - k, joints + 1, then, best, least);
                }
            }
        }
    }

    @Nullable
    static BlockPos switchAhead(TrolleyPole.Contact c, int heading, List<Span> spans, double reach) {
        for (int end = 0; end < 2; end++) {
            if (heading == 0 || end == (heading > 0 ? 1 : 0)) {
                BlockPos found = switchBehind(c.span, end, reach - c.span.at(c.t).distanceTo(c.span.end(end)), spans, 0);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    @Nullable
    private static BlockPos switchBehind(Span s, int end, double left, List<Span> spans, int joints) {
        if (!(left < 0.0) && joints <= 4) {
            for (Span o : spans) {
                int k = o.wire().equals(s.wire()) ? -1 : s.meets(end, o);
                if (k >= 0) {
                    if (o.rail() != null && o.node(k).equals(o.rail().stem()) && (s.rail() == null || !s.rail().fitting().equals(o.rail().fitting()))) {
                        return o.rail().fitting();
                    }

                    if (o.open(k, s)) {
                        BlockPos found = switchBehind(o, 1 - k, left - o.a().distanceTo(o.b()), spans, o.inOneFittingWith(s) ? joints : joints + 1);
                        if (found != null) {
                            return found;
                        }
                    }
                }
            }

            return null;
        } else {
            return null;
        }
    }

    @Nullable
    TrolleyPole.Contact led(List<TrolleyPole.Contact> mine, TrolleyLimits lim) {
        TrolleyPole.Contact best = null;
        double least = 0.45;

        for (TrolleyPole.Contact c : mine) {
            double miss = Math.toRadians(Math.abs(c.yaw - this.aim)) * this.length(lim) * Math.cos(Math.toRadians(c.pitch));
            if (!(miss >= least)) {
                least = miss;
                best = c;
            }
        }

        return best;
    }

    float yawInReach(float yaw, TrolleyLimits lim) {
        if (this.rope != null && this.rope.end != null && !this.slack(yaw, lim)) {
            Vec3 d = this.rope.end.subtract(this.pivot());
            double ok = Mth.clamp(Math.toDegrees(Math.atan2(d.x, d.z)), -lim.yaw(), lim.yaw());
            double far = yaw;
            if (!this.slack(ok, lim)) {
                return (float)ok;
            }

            for (int i = 0; i < 10; i++) {
                double m = (ok + far) / 2.0;
                if (this.slack(m, lim)) {
                    ok = m;
                } else {
                    far = m;
                }
            }

            return (float)ok;
        } else {
            return yaw;
        }
    }

    private boolean slack(double yaw, TrolleyLimits lim) {
        return this.ring(yaw, 2.0, this.length(lim)).distanceTo(this.rope.end) <= this.rope.length + 0.02;
    }

    public float ropeLimit(double yaw, TrolleyLimits lim) {
        if (this.rope != null && this.rope.end != null) {
            double lo = 2.0;
            double length = this.length(lim);
            if (this.ring(yaw, lo, length).distanceTo(this.rope.end) > this.rope.length + 0.001) {
                return 2.0F;
            }

            for (double p = lo + 1.0; ; p++) {
                if (p >= lim.pitch()) {
                    return lim.pitch();
                }

                if (this.ring(yaw, p, length).distanceTo(this.rope.end) <= this.rope.length) {
                    lo = p;
                    continue;
                }

                double hi = p;

                for (int i = 0; i < 12; i++) {
                    double m = (lo + hi) / 2.0;
                    if (this.ring(yaw, m, length).distanceTo(this.rope.end) <= this.rope.length) {
                        lo = m;
                    } else {
                        hi = m;
                    }
                }

                return (float)lo;
            }
        } else {
            return lim.pitch();
        }
    }

    public double shortest(TrolleyLimits lim) {
        return this.rope != null && this.rope.end != null ? this.ring(0.0, 2.0, this.length(lim)).distanceTo(this.rope.end) : 0.0;
    }

    public double longest(TrolleyLimits lim) {
        if (this.rope != null && this.rope.end != null) {
            double d = 0.0;

            for (double y = -lim.yaw(); y <= lim.yaw(); y += lim.yaw()) {
                d = Math.max(d, this.ring(y, lim.pitch(), this.length(lim)).distanceTo(this.rope.end));
            }

            return Math.max(d + 0.3, Math.min(lim.rope(), d + 4.0));
        } else {
            return lim.rope();
        }
    }

    public double ropeSpan(TrolleyLimits lim) {
        return this.rope != null && this.rope.end != null ? this.ring(this.yaw, this.pitch, this.length(lim)).distanceTo(this.rope.end) : 0.0;
    }

    double tied(TrolleyLimits lim, double slack) {
        if (this.rope != null && this.rope.home != null) {
            boolean down = this.state == TrolleyPole.State.DOWN;
            return this.ring(down ? 0.0 : this.yaw, down ? 2.0 : this.pitch, this.length(lim)).distanceTo(this.rope.home)
                + (this.state == TrolleyPole.State.ON ? slack : 0.0);
        } else {
            return 0.0;
        }
    }

    static double soft(double speed, double left, double drift, double most, double gain) {
        if (Math.abs(drift) > most) {
            drift = 0.0;
        }

        double rest = left - drift;
        double far = Math.abs(rest);
        double to = Math.min(Math.min(most, far), brake(far, gain));
        return Mth.clamp(drift + Math.signum(rest) * to, speed - gain, speed + gain);
    }

    private static double brake(double far, double gain) {
        return Math.sqrt(gain * gain / 4.0 + 2.0 * gain * far) - gain / 2.0;
    }

    private double most(double most, TrolleyLimits lim) {
        return Math.min(most, Math.toDegrees(0.32 / this.length(lim)));
    }

    void moveToGoal(TrolleyLimits lim) {
        this.moveTo(this.goalPitch, this.goalYaw, lim);
    }

    void moveToSeenGoal(TrolleyLimits lim) {
        this.contact = null;
        this.moveTo(this.lastPitch + (this.goalPitch - this.lastPitch) * 0.35F, this.lastYaw + (this.goalYaw - this.lastYaw) * 0.35F, lim);
    }

    private void moveTo(float toPitch, float toYaw, TrolleyLimits lim) {
        double up = this.most(3.0, lim);
        double aside = this.most(3.5, lim);
        this.pitchSpeed = Math.max(
            soft(this.pitchSpeed, toPitch - this.pitch, toPitch - this.lastPitch, up, up / 8.0), -brake(Math.max(0.0F, this.pitch - 2.0F), up / 8.0)
        );
        this.yawSpeed = soft(this.yawSpeed, toYaw - this.yaw, toYaw - this.lastYaw, aside, aside / 8.0);
        this.pitch += (float)this.pitchSpeed;
        this.yaw += (float)this.yawSpeed;
        this.lastPitch = toPitch;
        this.lastYaw = toYaw;
    }

    void at(TrolleyPole.Contact c) {
        this.pitch = this.goalPitch = this.lastPitch = c.pitch;
        this.yaw = this.goalYaw = this.lastYaw = c.yaw;
        this.pitchSpeed = this.yawSpeed = 0.0;
    }

    void glideAt(TrolleyPole.Contact c, TrolleyLimits lim) {
        this.prevOffPitch = this.offPitch;
        this.prevOffYaw = this.offYaw;
        if (this.contact == null) {
            this.prevOffPitch = this.offPitch = this.pitch - c.pitch;
            this.prevOffYaw = this.offYaw = this.yaw - c.yaw;
        }

        this.contact = c;
        double up = this.most(3.0, lim);
        double aside = this.most(3.5, lim);
        this.pitchSpeed = soft(this.pitchSpeed, -this.offPitch, 0.0, up, up / 8.0);
        this.yawSpeed = soft(this.yawSpeed, -this.offYaw, 0.0, aside, aside / 8.0);
        this.offPitch += (float)this.pitchSpeed;
        this.offYaw += (float)this.yawSpeed;
        this.pitch = this.lastPitch = c.pitch + this.offPitch;
        this.yaw = this.lastYaw = c.yaw + this.offYaw;
    }

    void drawn(Frame f, TrolleyLimits lim) {
        Vec3 ahead = new Vec3(Math.sin(Math.toRadians(this.yaw)), 0.0, Math.cos(Math.toRadians(this.yaw)));
        Vec3 to = ahead;
        if (this.contact != null) {
            to = f.ownDirection(this.contact.span.along(this.contact.t)).normalize();
            if (to.dot(ahead) < 0.0) {
                to = to.scale(-1.0);
            }
        }

        this.prevAlong = this.along;
        this.along = this.along.lerp(to, 0.4);
        if (this.along.lengthSqr() < 0.001) {
            this.along = to;
        }

        if (this.rope != null) {
            double loose = Math.max(0.0, this.rope.length - this.ropeSpan(lim));
            this.rope.prevSlack = this.rope.slack < 0.0 ? loose : this.rope.slack;
            this.rope.slack = this.rope.prevSlack + (loose - this.rope.prevSlack) * 0.3;
        }
    }

    double ohms() {
        return this.gap > 0 ? 60.0 : 0.01 + 0.99 * this.wear * this.wear * this.wear;
    }

    @Nullable
    public Node node() {
        return this.node;
    }

    void touch(ServerLevel level, String name) {
        TrolleyPole.Contact c = this.contact;
        if (this.state != TrolleyPole.State.ON || c == null) {
            this.letGo(level);
        } else if (c.span.rail() != null) {
            this.letGoOfWire(level);
            this.node = c.span.rail().dead(c.t) ? null : c.span.feed(c.t);
        } else {
            WireSimulationState sim = InfrastructureSavedData.load(level).wireSimulationState;
            if (sim.getConnection(c.span.wire()) == null) {
                this.letGo(level);
            } else {
                if (this.handle == null || !this.handle.valid()) {
                    this.handle = sim.createHandle(name);
                    this.node = null;
                }

                if (this.node instanceof AttachedNode cut && c.span.wire().equals(this.cutOn) && sim.cutExists(this.handle, cut)) {
                    if (!(Math.abs(this.cutAt - c.t) > 1.0E-4)) {
                        return;
                    }

                    sim.relocateCut(this.handle, cut, (float)c.t);
                } else {
                    sim.removeCutsFrom(this.handle);
                    this.node = sim.createCut(this.handle, c.span.wire(), (float)c.t);
                    this.cutOn = c.span.wire();
                }

                this.cutAt = c.t;
            }
        }
    }

    void letGo(ServerLevel level) {
        this.letGoOfWire(level);
        this.node = null;
        this.amps = 0.0;
        this.splits = false;
    }

    /** What the wire carries on both sides of this pole: up to it and beyond it. */
    void measureWire(SimulationResults results, ServerLevel level) {
        this.splits = false;
        ConnectionEntry e = this.cutOn == null ? null : InfrastructureSavedData.load(level).wireSimulationState.getConnection(this.cutOn);
        if (e != null) {
            for (int i = 0; i < e.cuts.size(); i++) {
                if (e.cuts.get(i).node().equals(this.node)) {
                    this.before = current(results, i == 0 ? this.cutOn.node1() : e.cuts.get(i - 1).node(), this.node);
                    this.after = current(results, this.node, i == e.cuts.size() - 1 ? this.cutOn.node2() : e.cuts.get(i + 1).node());
                    this.splitAt = this.cutAt;
                    this.splits = true;
                    return;
                }
            }
        }
    }

    private static double current(SimulationResults results, Node from, Node to) {
        ElectricalProperties p = results.circuitBuilder.getConnectionProperties(from, to);
        double[] a = results.getVoltages(from);
        double[] b = results.getVoltages(to);
        if (p == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }

        double sum = 0.0;
        double squares = 0.0;

        for (int i = 0; i < a.length; i++) {
            double v = a[i] - b[i];
            sum += v;
            squares += v * v;
        }

        return (sum < 0.0 ? -1.0 : 1.0) * Math.sqrt(squares / a.length) / p.resistance();
    }

    /** Whether this pole takes its current out of the middle of that wire. */
    public boolean splits(InWorldNodeConnection wire) {
        return this.splits && this.state == TrolleyPole.State.ON && wire.equals(this.serverWire);
    }

    /** Where on the wire the pole stands, 0 at its first contact and 1 at its second. */
    public double splitAt() {
        return this.contact != null && this.contact.span.wire().equals(this.serverWire) ? this.contact.t : this.splitAt;
    }

    /** The current from the first contact of the wire up to the pole; negative = the other way. */
    public double before() {
        return this.before;
    }

    /** The current from the pole on to the second contact of the wire; negative = the other way. */
    public double after() {
        return this.after;
    }

    private void letGoOfWire(ServerLevel level) {
        if (this.handle != null && this.handle.valid()) {
            InfrastructureSavedData.load(level).wireSimulationState.invalidateHandle(this.handle);
        }

        this.handle = null;
        this.cutOn = null;
    }

    CompoundTag write(boolean toClient, double slack) {
        CompoundTag t = new CompoundTag();
        t.putByte("State", (byte)this.state.ordinal());
        if (!this.sections.isEmpty()) {
            t.putByteArray("Sections", this.sections.toByteArray());
        }

        t.putFloat("Pitch", this.pitch);
        t.putFloat("Yaw", this.yaw);
        t.putFloat("Miss", this.missPitch);
        if (this.wear > 0.0) {
            t.putFloat("Wear", (float)this.wear);
        }

        if (this.rope != null) {
            t.put("RopeTo", new IntArrayTag(new int[]{this.rope.to.getX(), this.rope.to.getY(), this.rope.to.getZ(), this.rope.node}));
            boolean home = !toClient && this.rope.inHand() && this.rope.home != null;
            t.putDouble("RopeLength", home ? this.tied(TrolleyLimits.get(), slack) : this.rope.length);
            if (!toClient) {
                t.putDouble("RopeSet", home ? this.tied(TrolleyLimits.get(), slack) : this.rope.set);
            } else if (this.rope.inHand()) {
                t.putInt("RopeIn", this.rope.heldBy);
            }
        }

        if (toClient) {
            t.putFloat("GoalPitch", this.goalPitch);
            t.putFloat("GoalYaw", this.goalYaw);
            t.putFloat("Amps", (float)this.amps);
            if (this.splits) {
                t.putFloat("WireBefore", (float)this.before);
                t.putFloat("WireAfter", (float)this.after);
                t.putFloat("WireAt", (float)this.splitAt);
            }
        }

        if (this.state == TrolleyPole.State.ON && this.contact != null) {
            InWorldNodeConnection w = this.contact.span.wire();
            t.put(
                "Wire",
                new IntArrayTag(
                    new int[]{
                        w.node1().id(),
                        w.node1().sourcePos().getX(),
                        w.node1().sourcePos().getY(),
                        w.node1().sourcePos().getZ(),
                        w.node2().id(),
                        w.node2().sourcePos().getX(),
                        w.node2().sourcePos().getY(),
                        w.node2().sourcePos().getZ()
                    }
                )
            );
        }

        return t;
    }

    void read(CompoundTag t, boolean fromServer, boolean first) {
        this.state = TrolleyPole.State.values()[Mth.clamp(t.getByte("State"), 0, TrolleyPole.State.values().length - 1)];
        this.sections.clear();
        if (t.contains("Sections", Tag.TAG_BYTE)) {
            // Before there were sections of 2 and 3 blocks only their number was kept.
            for (int i = t.getByte("Sections"); i > 0; i--) {
                this.addSection(1);
            }
        } else {
            for (byte b : t.getByteArray("Sections")) {
                this.addSection(Mth.clamp(b, 1, PoleSectionItem.LONGEST));
            }
        }

        this.missPitch = t.getFloat("Miss");
        this.wear = Mth.clamp(t.getFloat("Wear"), 0.0F, 1.0F);
        if (!fromServer || first) {
            this.pitch = this.prevPitch = this.goalPitch = this.lastPitch = t.contains("Pitch") ? t.getFloat("Pitch") : 2.0F;
            this.yaw = this.prevYaw = this.goalYaw = this.lastYaw = t.getFloat("Yaw");
        }

        int[] r = t.getIntArray("RopeTo");
        if (r.length != 4) {
            this.rope = null;
        } else {
            Vec3i to = new Vec3i(r[0], r[1], r[2]);
            if (this.rope == null || !this.rope.to.equals(to) || this.rope.node != r[3]) {
                this.rope = new TrolleyPole.Rope(to, r[3], 0.0);
            }

            this.rope.length = t.getDouble("RopeLength");
            this.rope.set = t.contains("RopeSet") ? t.getDouble("RopeSet") : this.rope.length;
            if (fromServer) {
                this.rope.heldBy = t.contains("RopeIn") ? t.getInt("RopeIn") : -1;
            }
        }

        if (fromServer) {
            this.goalPitch = t.getFloat("GoalPitch");
            this.goalYaw = t.getFloat("GoalYaw");
            this.amps = t.getFloat("Amps");
            this.splits = t.contains("WireAt");
            this.before = t.getFloat("WireBefore");
            this.after = t.getFloat("WireAfter");
            this.splitAt = t.getFloat("WireAt");
        }

        int[] w = t.getIntArray("Wire");
        this.serverWire = w.length != 8 ? null : new InWorldNodeConnection(new InWorldNode(w[0], w[1], w[2], w[3]), new InWorldNode(w[4], w[5], w[6], w[7]));
        if (this.state != TrolleyPole.State.ON) {
            this.contact = null;
        }
    }

    public double amps() {
        return this.amps;
    }

    public record Contact(Span span, double t, Vec3 own, float yaw, float pitch) {
    }

    public static final class Rope {
        public final Vec3i to;
        public final int node;
        public double length;
        public double set;
        @Nullable
        public Vec3 home;
        @Nullable
        public Vec3 end;
        public int heldBy = -1;
        public double slack = -1.0;
        public double prevSlack = -1.0;
        @Nullable
        Player holder;
        int missing;

        public Rope(Vec3i to, int node, double length) {
            this.to = to;
            this.node = node;
            this.length = this.set = length;
        }

        public boolean inHand() {
            return this.heldBy != -1;
        }
    }

    public enum State {
        DOWN,
        UP,
        ON,
        LOST;
    }

    public record Way(TrolleyPole.Contact to, int from, List<BlockPos> into) {
    }
}
