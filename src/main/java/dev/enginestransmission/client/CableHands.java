package dev.enginestransmission.client;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.content.wire.interaction.WireInteractionHandler;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.NodeConnectionPoint;
import com.george_vi.electroenergetics.foundation.QuadraticWireHelper;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.wire.CableWork;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A carrying cable that is being put up: loose from the support it is fixed to, over the clamp on the wire, to the hand of the player. */
final class CableHands {
    private static final int GOOD = 6866310;
    private static final int BAD = 12937327;
    /** A loose cable longer than this is not drawn, blocks. */
    private static final double FAR = 160.0;
    /** The support the cable would be fixed to if the player clicked now. */
    @Nullable
    private static InWorldNode target;

    private CableHands() {
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        target = null;
        if (mc.player != null && mc.level != null && mc.screen == null) {
            ItemStack stack = mc.player.getMainHandItem();
            if (stack.is(ETItems.CARRYING_CABLE.get())) {
                CableWork work = CableWork.of(stack);
                NodeConnectionPoint wire = WireInteractionHandler.targetedPoint;
                InWorldNode node = null;
                if (wire != null) {
                    node = work != null && work.hold().isEmpty() ? null : CableWork.end(mc.level, wire);
                } else if (mc.hitResult instanceof BlockHitResult hit && hit.getType() != Type.MISS) {
                    node = CableWork.contact(mc.level, hit.getBlockPos(), hit.getLocation());
                }

                Vec3 at = node == null ? null : node.getPosition(mc.level);
                if (at != null) {
                    boolean good = work == null || work.hold().isPresent() && !work.start().sourcePos().equals(node.sourcePos());
                    Outliner.getInstance()
                        .showAABB("et_cable_end", AABB.ofSize(at, 0.28, 0.28, 0.28))
                        .colored(good ? GOOD : BAD)
                        .disableLineNormals()
                        .lineWidth(0.03125F);
                    if (good && work != null) {
                        target = node;
                    }
                }
            }
        }
    }

    /** What a player holds; false = no cable that is being put up. */
    static boolean render(ClientLevel level, Player player, Vec3 eye, float pt, PoseStack ms, MultiBufferSource buffer) {
        CableWork work = CableWork.of(player.getMainHandItem());
        Vec3 from = work == null ? null : work.start().getPosition(level, pt);
        if (from == null || from.distanceToSqr(eye) > FAR * FAR) {
            return false;
        }

        TensionRenderer.end(level, work.start(), from, ms, buffer);
        Vec3 last = from.add(0.0, TensionRenderer.HEIGHT, 0.0);
        if (work.hold().isPresent()) {
            NodeConnectionPoint p = work.hold().get();
            Vec3 a = p.node1().getPosition(level, pt);
            Vec3 b = p.node2().getPosition(level, pt);
            WireData data = WireRenderer.getConnectionData(p.connection());
            if (a != null && b != null && data != null) {
                float sag = data.getSag(a.distanceTo(b));
                Vec3 at = QuadraticWireHelper.posAt(a, b, p.point(), sag);
                ms.pushPose();
                ms.translate(at.x, at.y, at.z);
                ms.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(b.x - a.x, b.z - a.z)) + 90.0F));
                ms.mulPose(Axis.XP.rotationDegrees(180.0F));
                TensionRenderer.onWire(true, ms, buffer, TensionRenderer.light(level, at), QuadraticWireHelper.pointElevationInDegrees(a, b, p.point(), sag));
                ms.popPose();
                Vec3 ring = at.add(0.0, 0.2, 0.0);
                loose(level, last, ring, 0.02, ms, buffer);
                last = ring;
            }
        }

        InWorldNode to = player == Minecraft.getInstance().player ? target : null;
        Vec3 end = to == null ? null : to.getPosition(level, pt);
        loose(level, last, end == null ? player.getRopeHoldPosition(pt) : end.add(0.0, TensionRenderer.HEIGHT, 0.0), 0.08, ms, buffer);
        return true;
    }

    /** A piece that is not tight yet. It hangs down by so much of its length. */
    private static void loose(ClientLevel level, Vec3 a, Vec3 b, double slack, PoseStack ms, MultiBufferSource buffer) {
        double length = a.distanceTo(b);
        if (length > 0.01 && length < FAR) {
            double dip = Math.min(1.2, slack * length);
            int pieces = Math.clamp(Math.round(length), 6, 24);
            Vec3 last = a;
            for (int i = 1; i <= pieces; i++) {
                double t = (double)i / pieces;
                Vec3 next = a.lerp(b, t).add(0.0, -4.0 * dip * t * (1.0 - t), 0.0);
                TensionRenderer.cable(level, last, next, ms, buffer);
                last = next;
            }
        }
    }
}
