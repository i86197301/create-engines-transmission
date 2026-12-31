package dev.enginestransmission.wire;

import com.george_vi.electroenergetics.CEERegistries;
import com.george_vi.electroenergetics.content.wire.WireAttachment;
import com.george_vi.electroenergetics.content.wire.WireAttachmentType;
import com.george_vi.electroenergetics.content.wire.interaction.WireInteractionBehaviour;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import dev.enginestransmission.registry.ETItems;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.data.Pair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What pulls a long wire up: a carrying cable above it, that it hangs on by droppers, does so all the way; tensioners on it do nearly as well, one for every 4 blocks. */
public final class Tension {
    private static final DeferredRegister<WireAttachmentType> TYPES = DeferredRegister.create(
        CEERegistries.WIRE_ATTACHMENT_TYPE, "create_engines_transmission"
    );
    private static final DeferredRegister<WireInteractionBehaviour> CLICKS = DeferredRegister.create(
        CEERegistries.WIRE_INTERACTION_BEHAVIOUR, "create_engines_transmission"
    );
    public static final DeferredHolder<WireAttachmentType, TautAttachment> TENSIONER = TYPES.register(
        "wire_tensioner", () -> new TautAttachment(ETItems.WIRE_TENSIONER, false)
    );
    public static final DeferredHolder<WireAttachmentType, TautAttachment> CABLE = TYPES.register(
        "carrying_cable", () -> new TautAttachment(ETItems.CARRYING_CABLE, true)
    );
    /** How much of its sag a wire loses with all the tensioners it needs. */
    private static final double WITH_TENSIONERS = 0.9;
    /** How long it takes to pull a wire up, ticks. */
    private static final double PULL = 30.0;
    /** The tick at which it began. */
    private static final String AT = "At";
    /** One tensioner pulls up so many blocks of a wire. */
    private static final double BLOCKS = 4.0;
    private static final double MOST = 64.0;
    /** The time on the player's screen, ticks; NaN where there is none, and there a wire is pulled up at once. */
    private static volatile double now = Double.NaN;

    private Tension() {
    }

    public static void register(IEventBus bus) {
        CLICKS.register("wire_tensioner", TensionerClicks::new);
        CLICKS.register("carrying_cable", CableClicks::new);
        TYPES.register(bus);
        CLICKS.register(bus);
    }

    public static void clock(double ticks) {
        now = ticks;
    }

    /** Whether a wire has a carrying cable, or else a tensioner. */
    public static boolean has(WireData data, boolean cable) {
        return where(data, cable) >= 0.0F;
    }

    /** Where the clamp of the carrying cable is on the wire, or the tensioner; -1 = there is none. */
    public static float where(WireData data, boolean cable) {
        List<Pair<Float, WireAttachment>> all = data.attachments();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getSecond().type instanceof TautAttachment t && t.cable == cable) {
                return all.get(i).getFirst();
            }
        }

        return -1.0F;
    }

    /** How many tensioners pull a wire of this length up as far as they can. */
    static int need(WireData data) {
        return (int)Math.clamp(Math.ceil(data.length / BLOCKS - 0.01), 1.0, MOST);
    }

    /** Where the next one goes for all of them to stand evenly in the end: as far as can be from those that are there. */
    static float next(WireData data) {
        int all = need(data);
        float best = 0.5F;
        double most = -1.0;
        for (int i = 0; i < all; i++) {
            float place = (i + 0.5F) / all;
            // Of equal ones, that nearer to the middle.
            double free = 1.0 - 0.001 * Math.abs(place - 0.5);
            for (Pair<Float, WireAttachment> a : data.attachments()) {
                if (a.getSecond().type instanceof TautAttachment) {
                    free = Math.min(free, Math.abs(place - a.getFirst()) - 0.001 * Math.abs(place - 0.5));
                }
            }

            if (free > most) {
                most = free;
                best = place;
            }
        }

        return best;
    }

    /** How many tensioners it has. */
    static int count(WireData data) {
        int n = 0;
        for (Pair<Float, WireAttachment> a : data.attachments()) {
            if (a.getSecond().type instanceof TautAttachment t && !t.cable) {
                n++;
            }
        }

        return n;
    }

    /** What is left of the sag of a wire. */
    public static float sag(WireData data, float sag) {
        if (sag == 0.0F) {
            return 0.0F;
        }

        double tensioners = 0.0;
        double left = 1.0;
        List<Pair<Float, WireAttachment>> all = data.attachments();
        for (int i = 0; i < all.size(); i++) {
            WireAttachment a = all.get(i).getSecond();
            if (a.type instanceof TautAttachment t) {
                double done = Math.clamp(pulled(a), 0.0, 1.0);
                done = done * done * (3.0 - 2.0 * done);
                if (t.cable) {
                    left = Math.min(left, 1.0 - done);
                } else {
                    tensioners += done;
                }
            }
        }

        if (tensioners > 0.0) {
            left = Math.min(left, 1.0 - WITH_TENSIONERS * Math.min(1.0, tensioners / need(data)));
        }

        return (float)(sag * left);
    }

    /** Whether a wire is being pulled up right now. */
    public static boolean moves(WireData data) {
        List<Pair<Float, WireAttachment>> all = data.attachments();
        for (int i = 0; i < all.size(); i++) {
            WireAttachment a = all.get(i).getSecond();
            if (a.type instanceof TautAttachment && pulled(a) < 1.0) {
                return true;
            }
        }

        return false;
    }

    private static double pulled(WireAttachment a) {
        double t = now;
        if (Double.isNaN(t) || !a.data.contains(AT)) {
            return 1.0;
        }

        double gone = t - a.data.getLong(AT);
        return gone < -100.0 ? 1.0 : gone / PULL;
    }

    static Vec3 at(ServerLevel level, InWorldNode node) {
        Vec3 p = node.getPosition(level);
        return p == null ? node.sourcePos().getCenter() : p;
    }

    /** Puts a tensioner or a carrying cable on a wire, at this place or, if it is taken, at the nearest free one tried; false = there is no room. */
    static boolean put(InfrastructureSavedData sd, ServerLevel level, InWorldNodeConnection wire, WireData data, TautAttachment type, float where) {
        double length = at(level, wire.node1()).distanceTo(at(level, wire.node2()));
        WireAttachment on = new WireAttachment(type);
        float edge = (float)Math.min(0.5, (type.getWidth(on) / 2.0F + 0.15) / length);
        // Step by step away from the place, now to one side, now to the other.
        float step = (float)(0.5 / Math.max(length, 1.0));
        for (int i = 0; i * step <= 2.0F; i++) {
            float place = Math.clamp(where + (i % 2 == 0 ? i / 2 : -(i + 1) / 2) * step, edge, 1.0F - edge);
            boolean free = true;
            for (Pair<Float, WireAttachment> a : data.attachments()) {
                free &= Math.abs(place - a.getFirst()) * length > (a.getSecond().getWidth() + type.getWidth(on)) / 2.0F;
            }

            if (free) {
                on.data.putLong(AT, level.getGameTime());
                List<Pair<Float, WireAttachment>> all = new ArrayList<>(data.attachments());
                all.add(Pair.of(place, on));
                sd.setConnectionData(wire, new WireData(data.wireType(), data.temperature(), all, data.length));
                sd.setDirty();
                return true;
            }
        }

        return false;
    }
}
