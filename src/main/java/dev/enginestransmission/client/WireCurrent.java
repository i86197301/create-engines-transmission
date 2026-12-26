package dev.enginestransmission.client;

import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.nodes.NodeConnectionPoint;
import dev.enginestransmission.trolley.TrolleyBaseBlockEntity;
import dev.enginestransmission.trolley.TrolleyPole;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * The current at one place of a wire that trolley poles stand on. A clamp meter works out one current for the whole wire from the voltages
 * at its ends, so it would show a part of the poles' current ahead of them too, where nothing flows.
 */
public final class WireCurrent {
    private WireCurrent() {
    }

    /** What to show at this point; whole = what the meter has worked out for the whole wire. */
    public static float at(@Nullable NodeConnectionPoint point, float whole) {
        Minecraft mc = Minecraft.getInstance();
        if (point == null || mc.level == null) {
            return whole;
        }

        InWorldNodeConnection wire = point.connection();
        boolean along = wire.node1().equals(point.node1());
        double at = along ? point.point() : 1.0 - point.point();
        TrolleyPole behind = null;
        TrolleyPole ahead = null;

        for (TrolleyBaseBlockEntity be : TrolleyBaseBlockEntity.all(mc.level)) {
            for (TrolleyPole p : be.poles) {
                if (p.splits(wire)) {
                    if (p.splitAt() <= at) {
                        behind = behind == null || p.splitAt() > behind.splitAt() ? p : behind;
                    } else {
                        ahead = ahead == null || p.splitAt() < ahead.splitAt() ? p : ahead;
                    }
                }
            }
        }

        if (behind == null && ahead == null) {
            return whole;
        }

        double amps = behind != null ? behind.after() : ahead.before();
        return (float)(along ? amps : -amps);
    }
}
