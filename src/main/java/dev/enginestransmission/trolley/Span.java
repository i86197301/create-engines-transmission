package dev.enginestransmission.trolley;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.WireType;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireSimulationState;
import com.george_vi.electroenergetics.simulation.infrastructure.detached_nodes.DetachedNodeHelper;
import dev.enginestransmission.client.ClientSpans;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record Span(InWorldNodeConnection wire, Vec3 a, Vec3 b, float sag, @Nullable Span.Rail rail) {
    public Span(InWorldNodeConnection wire, Vec3 a, Vec3 b, float sag) {
        this(wire, a, b, sag, null);
    }

    public Vec3 end(int i) {
        return i == 0 ? this.a : this.b;
    }

    public InWorldNode node(int i) {
        return i == 0 ? this.wire.node1() : this.wire.node2();
    }

    public int meets(int i, Span o) {
        for (int k = 0; k < 2; k++) {
            if (o.node(k).equals(this.node(i)) || this.rail != null && o.rail != null && o.end(k).distanceToSqr(this.end(i)) < 1.0E-4) {
                return k;
            }
        }

        return -1;
    }

    public boolean open(int k, Span from) {
        if (this.rail == null) {
            return true;
        }

        if (this.inOneFittingWith(from)) {
            // Within a fitting only the pieces of one bent wire lead on into each other.
            return this.rail.bend != null && from.rail.bend != null && this.rail.bend.rail == from.rail.bend.rail;
        }

        return this.rail.set || !this.node(k).equals(this.rail.stem);
    }

    public boolean inOneFittingWith(Span o) {
        return this.rail != null && o.rail != null && this.rail.fitting.equals(o.rail.fitting);
    }

    /** The contact that feeds a pole standing here. A bend has none of its own: it takes the nearer end of its wire. */
    public InWorldNode feed(double t) {
        return this.rail != null && this.rail.bend != null ? this.rail.bend.feed : this.node(t < 0.5 ? 0 : 1);
    }

    public Vec3 at(double t) {
        double y = 0.2 * this.a.distanceTo(this.b) * this.sag * t * (t - 1.0);
        return new Vec3(this.a.x + (this.b.x - this.a.x) * t, this.a.y + (this.b.y - this.a.y) * t + y, this.a.z + (this.b.z - this.a.z) * t);
    }

    public Vec3 along(double t) {
        double t1 = Mth.clamp(t - 0.01, 0.0, 1.0);
        double t2 = Mth.clamp(t + 0.01, 0.0, 1.0);
        return this.at(t2).subtract(this.at(t1)).normalize();
    }

    public void crossings(Vec3 c, double r, DoubleConsumer out) {
        double length = this.a.distanceTo(this.b);
        if (!(length < 0.001)) {
            Vec3 dir = this.b.subtract(this.a).scale(1.0 / length);
            double mid = c.subtract(this.a).dot(dir);
            double reach = r + 1.0;
            double from = Math.max(0.0, mid - reach);
            double to = Math.min(length, mid + reach);
            if (!(from >= to)) {
                int n = Math.max(2, Mth.ceil((to - from) * 3.0));
                double t0 = from / length;
                double f0 = this.off(t0, c, r);

                for (int i = 1; i <= n; i++) {
                    double t1 = (from + (to - from) * i / n) / length;
                    double f1 = this.off(t1, c, r);
                    if (f0 == 0.0) {
                        out.accept(t0);
                    } else if (f0 * f1 < 0.0) {
                        double lo = t0;
                        double hi = t1;
                        double flo = f0;

                        for (int k = 0; k < 24; k++) {
                            double m = (lo + hi) / 2.0;
                            double fm = this.off(m, c, r);
                            if (flo * fm <= 0.0) {
                                hi = m;
                            } else {
                                lo = m;
                                flo = fm;
                            }
                        }

                        out.accept((lo + hi) / 2.0);
                    }

                    t0 = t1;
                    f0 = f1;
                }

                if (f0 == 0.0) {
                    out.accept(t0);
                }
            }
        }
    }

    public boolean within(Vec3 c, double r) {
        Vec3 d = this.b.subtract(this.a);
        double t = Mth.clamp(c.subtract(this.a).dot(d) / Math.max(d.lengthSqr(), 1.0E-9), 0.0, 1.0);
        return this.a.add(d.scale(t)).distanceToSqr(c) <= r * r;
    }

    private double off(double t, Vec3 c, double r) {
        return this.at(t).distanceTo(c) - r;
    }

    public static boolean conducts(WireType type) {
        return !type.insulated() && !type.isDecorative();
    }

    public static boolean own(Level level, InWorldNodeConnection wire, BlockPos base, SubLevelAccess body) {
        for (InWorldNode n : new InWorldNode[]{wire.node1(), wire.node2()}) {
            if (DetachedNodeHelper.isDetached(n) || n.sourcePos().equals(base)) {
                return true;
            }

            if (body != null && SableCompanion.INSTANCE.getContaining(level, n.sourcePos()) == body) {
                return true;
            }
        }

        return false;
    }

    public static List<Span> near(Level level, Vec3 c, double r, BlockPos base, SubLevelAccess body) {
        List<Span> out = new ArrayList<>();
        FittingBlockEntity.near(level, c, r, out);
        if (level.isClientSide) {
            out.addAll(ClientSpans.near(level, c, r, base, body));
        }

        if (!(level instanceof ServerLevel sl)) {
            return out;
        } else {
            WireSimulationState sim = InfrastructureSavedData.load(sl).wireSimulationState;
            Map<InWorldNodeConnection, Span> found = new HashMap<>();

            for (int x = section(c.x - r); x <= section(c.x + r); x++) {
                for (int y = section(c.y - r); y <= section(c.y + r); y++) {
                    for (int z = section(c.z - r); z <= section(c.z + r); z++) {
                        sim.getConnectionsInSection(SectionPos.asLong(x, y, z), (wire, e) -> {
                            if (!found.containsKey(wire) && (e.isCatenary || conducts(e.wireData.wireType())) && !own(level, wire, base, body)) {
                                found.put(wire, new Span(wire, e.pos1, e.pos2, e.isCatenary ? 0.0F : e.wireData.getSag(e.pos1.distanceTo(e.pos2))));
                            }
                        });
                    }
                }
            }

            out.addAll(found.values());
            return out;
        }
    }

    private static int section(double v) {
        return Mth.floor(v) >> 4;
    }

    /** Which of the fitting's wires a piece of a bent wire belongs to, and the contact that feeds it. */
    public record Bend(int rail, InWorldNode feed) {
    }

    public record Rail(BlockPos fitting, @Nullable InWorldNode stem, int way, boolean set, double dead0, double dead1, @Nullable Span.Bend bend) {
        public boolean dead(double t) {
            return this.dead1 > this.dead0 && t > this.dead0 && t < this.dead1;
        }
    }
}
