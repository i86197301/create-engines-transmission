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

/** What pulls a long wire up: a carrying cable above it, that it hangs on by droppers, does so all the way; a tensioner on it only by half. */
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
    /** How much of its sag a wire keeps with a tensioner on it. */
    private static final float WITH_TENSIONER = 0.5F;
    /** How long it takes to pull a wire up, ticks. */
    private static final double PULL = 30.0;
    /** The tick at which it began. */
    private static final String AT = "At";
    /** Places tried one after another if something hangs on the wire just where it was clicked. */
    private static final float[] PLACES = new float[]{0.5F, 0.4F, 0.6F, 0.3F, 0.7F, 0.2F, 0.8F, 0.1F, 0.9F};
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

    /** What is left of the sag of a wire. */
    public static float sag(WireData data, float sag) {
        if (sag == 0.0F || WireRun.isTaut(data.length)) {
            return 0.0F;
        }

        float left = 1.0F;
        List<Pair<Float, WireAttachment>> all = data.attachments();
        for (int i = 0; i < all.size(); i++) {
            WireAttachment a = all.get(i).getSecond();
            if (a.type instanceof TautAttachment t) {
                double done = Math.clamp(pulled(a), 0.0, 1.0);
                done = done * done * (3.0 - 2.0 * done);
                left = Math.min(left, (float)(1.0 - done * (t.cable ? 1.0 : 1.0 - WITH_TENSIONER)));
            }
        }

        return sag * left;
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
        for (int i = -1; i < PLACES.length; i++) {
            float place = Math.clamp(i < 0 ? where : PLACES[i], edge, 1.0F - edge);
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
