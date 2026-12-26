package dev.enginestransmission.client;

import com.george_vi.electroenergetics.client.WireRenderer;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNode;
import com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection;
import com.george_vi.electroenergetics.foundation.QuadraticWireHelper;
import com.george_vi.electroenergetics.simulation.infrastructure.WireData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.enginestransmission.trolley.SupportBlock;
import dev.enginestransmission.wire.Tension;
import net.createmod.catnip.data.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;

/** Tensioners on wires, and the carrying cables above them with the droppers that hold the wire. */
@EventBusSubscriber(modid = "create_engines_transmission", value = Dist.CLIENT)
public final class TensionRenderer {
    private static final BlockState ANY = Blocks.ANDESITE.defaultBlockState();
    /** How high above the ends of the wire the ends of the cable are, blocks. */
    static final double HEIGHT = 0.95;
    /** How far the cable hangs down in the middle: so much of its length, but not more than so many blocks. */
    private static final double DIP = 0.03;
    private static final double MOST_DIP = 0.6;
    private static final double BETWEEN_DROPPERS = 2.5;
    /** The top of a support's beam above its contacts, blocks. */
    private static final double BEAM = 0.48;
    private static final double SEEN = 160.0;
    private static final double DROPPERS_SEEN = 80.0;

    private TensionRenderer() {
    }

    /** What sits on the wire itself. The wire runs along x here, and y points up. */
    public static void onWire(boolean cable, PoseStack ms, MultiBufferSource buffer, int light, float pitch) {
        ms.pushPose();
        ms.mulPose(Axis.ZP.rotationDegrees(180.0F - pitch));
        TrolleyRenderer.draw(cable ? ETPartials.LINE_CABLE_CLAMP : ETPartials.LINE_TENSIONER, ANY, ms, buffer, light, 0);
        ms.popPose();
    }

    /** A wire is pulled up by the clock of whoever looks at it. */
    @SubscribeEvent
    public static void clock(RenderFrameEvent.Pre event) {
        ClientLevel level = Minecraft.getInstance().level;
        Tension.clock(level == null ? Double.NaN : level.getGameTime() + (double)event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void cables(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() == Stage.AFTER_BLOCK_ENTITIES && mc.level != null && !WireRenderer.WIRE_CONNECTIONS.isEmpty()) {
            Vec3 eye = event.getCamera().getPosition();
            MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
            PoseStack ms = event.getPoseStack();
            float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            boolean any = false;
            ms.pushPose();
            ms.translate(-eye.x, -eye.y, -eye.z);
            for (Pair<InWorldNodeConnection, WireData> w : WireRenderer.WIRE_CONNECTIONS) {
                float clamp = w.getSecond().attachments().isEmpty() ? -1.0F : Tension.where(w.getSecond(), true);
                if (clamp >= 0.0F) {
                    InWorldNode n1 = w.getFirst().node1();
                    InWorldNode n2 = w.getFirst().node2();
                    Vec3 a = n1.getPosition(mc.level, pt);
                    Vec3 b = n2.getPosition(mc.level, pt);
                    if (a != null && b != null) {
                        AABB box = new AABB(a, b).expandTowards(0.0, HEIGHT, 0.0);
                        if (box.distanceToSqr(eye) < SEEN * SEEN && event.getFrustum().isVisible(box)) {
                            span(mc.level, n1, n2, a, b, clamp, w.getSecond().getSag(a.distanceTo(b)), eye, ms, buffer);
                            any = true;
                        }
                    }
                }
            }

            for (Player p : mc.level.players()) {
                any |= CableHands.render(mc.level, p, eye, pt, ms, buffer);
            }

            ms.popPose();
            if (any) {
                buffer.endBatch(RenderType.cutout());
            }
        }
    }

    private static void span(
        ClientLevel level, InWorldNode n1, InWorldNode n2, Vec3 a, Vec3 b, float clamp, float sag, Vec3 eye, PoseStack ms, MultiBufferSource buffer
    ) {
        double length = a.distanceTo(b);
        double dip = Math.min(MOST_DIP, DIP * length);
        int pieces = Math.clamp(Math.round(length / 1.5), 4, 32);
        Vec3 last = above(a, b, 0.0, dip);
        for (int i = 1; i <= pieces; i++) {
            Vec3 next = above(a, b, (double)i / pieces, dip);
            cable(level, last, next, ms, buffer);
            last = next;
        }

        end(level, n1, a, ms, buffer);
        end(level, n2, b, ms, buffer);
        int spans = Math.max(2, (int)Math.round(length / BETWEEN_DROPPERS));
        for (int i = 0; i < spans; i++) {
            double t = i == 0 ? clamp : (double)i / spans;
            Vec3 on = QuadraticWireHelper.posAt(a, b, (float)t, sag);
            if ((i == 0 || Math.abs(t - clamp) * length > 0.8) && on.distanceToSqr(eye) < DROPPERS_SEEN * DROPPERS_SEEN) {
                SupportRenderer.part(ETPartials.LINE_DROPPER, on, above(a, b, t, dip), 1.0F, ANY, ms, buffer, light(level, on.add(0.0, 0.3, 0.0)));
            }
        }
    }

    static void cable(ClientLevel level, Vec3 from, Vec3 to, PoseStack ms, MultiBufferSource buffer) {
        SupportRenderer.part(ETPartials.LINE_CABLE, from, to, 1.0F, ANY, ms, buffer, light(level, from.lerp(to, 0.5)));
    }

    private static Vec3 above(Vec3 a, Vec3 b, double t, double dip) {
        return a.lerp(b, t).add(0.0, HEIGHT - 4.0 * dip * t * (1.0 - t), 0.0);
    }

    /** What holds the end of a cable: an insulator on the beam of a support, or a post on whatever else the wire is hooked to. */
    static void end(ClientLevel level, InWorldNode node, Vec3 at, PoseStack ms, MultiBufferSource buffer) {
        boolean support = level.getBlockState(node.sourcePos()).getBlock() instanceof SupportBlock;
        Vec3 top = at.add(0.0, HEIGHT, 0.0);
        SupportRenderer.part(ETPartials.LINE_SADDLE, at.add(0.0, support ? BEAM : 0.0, 0.0), top, 1.0F, ANY, ms, buffer, light(level, top));
    }

    static int light(ClientLevel level, Vec3 at) {
        return LevelRenderer.getLightColor(level, BlockPos.containing(at));
    }
}
