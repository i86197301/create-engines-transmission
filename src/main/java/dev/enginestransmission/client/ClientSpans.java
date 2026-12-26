package dev.enginestransmission.client;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.content.railway_electrification.catenary.CatenaryConnection;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import dev.enginestransmission.trolley.Span;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.data.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ClientSpans {
    private ClientSpans() {
    }

    public static List<Span> near(Level level, Vec3 c, double r, BlockPos base, SubLevelAccess body) {
        List<Span> out = new ArrayList<>();
        AABB box = AABB.ofSize(c, 2.0 * r, 2.0 * r, 2.0 * r);

        for (Pair<InWorldNodeConnection, WireData> w : WireRenderer.WIRE_CONNECTIONS) {
            InWorldNodeConnection wire = w.getFirst();
            WireData data = w.getSecond();
            if (Span.conducts(data.wireType())) {
                Vec3 a = wire.node1().getPosition(level);
                Vec3 b = wire.node2().getPosition(level);
                if (a != null && b != null) {
                    double length = a.distanceTo(b);
                    float sag = data.getSag(length);
                    if (new AABB(a, b).expandTowards(0.0, -0.05 * sag * length - 0.1, 0.0).intersects(box) && !Span.own(level, wire, base, body)) {
                        out.add(new Span(wire, a, b, sag));
                    }
                }
            }
        }

        for (CatenaryConnection k : WireRenderer.CATENARY) {
            InWorldNodeConnection wire = new InWorldNodeConnection(new InWorldNode(0, k.pos1()), new InWorldNode(0, k.pos2()));
            Vec3 a = wire.node1().sourcePos().getBottomCenter();
            Vec3 b = wire.node2().sourcePos().getBottomCenter();
            if (new AABB(a, b).inflate(0.1).intersects(box) && !Span.own(level, wire, base, body)) {
                out.add(new Span(wire, a, b, 0.0F));
            }
        }

        return out;
    }
}
