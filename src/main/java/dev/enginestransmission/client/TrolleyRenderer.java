package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.registry.ETComponents;
import dev.enginestransmission.registry.ETItems;
import dev.enginestransmission.trolley.Frame;
import dev.enginestransmission.trolley.TrolleyBaseBlock;
import dev.enginestransmission.trolley.TrolleyBaseBlockEntity;
import dev.enginestransmission.trolley.TrolleyLimits;
import dev.enginestransmission.trolley.TrolleyPole;
import dev.enginestransmission.trolley.TrolleyRopeItem;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class TrolleyRenderer extends SafeBlockEntityRenderer<TrolleyBaseBlockEntity> {
    private static final int PLUS = -3133400;
    private static final int MINUS = -13606712;
    private static final int ROPE_PIECES = 14;
    private static final double SPRING_X = 2.45;
    private static final double HOLDER_END = 22.0;
    private static final double SIGN_AT = 34.0;
    private static final double FIRST_SECTION = 48.0;
    private static final double INSERT_DEEP = 0.5;
    private static final double[] SPRING_FRONT = new double[]{2.2, -0.6};
    private static final double[] SPRING_REAR = new double[]{0.55, 20.0};
    private static final double[] DAMPER_FRONT = new double[]{2.75, -0.9};
    private static final double[] DAMPER_REAR = new double[]{1.7, 12.5};

    public TrolleyRenderer(Context ctx) {
    }

    protected void renderSafe(TrolleyBaseBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (s.getBlock() instanceof TrolleyBaseBlock) {
            TrolleyLimits lim = TrolleyLimits.get();
            ClientSubLevelAccess body = SableCompanion.INSTANCE.getContainingClient(be.getBlockPos());
            Frame f = new Frame(be.getBlockPos(), be.turns(), body == null ? null : body.renderPose(pt));
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90 * be.turns()));
            ms.translate(-0.5, 0.0, -0.5);
            Vec3 down = f.ownDirection(new Vec3(0.0, -1.0, 0.0));

            for (TrolleyPole p : be.poles) {
                float yaw = Mth.lerp(pt, p.prevYaw, p.yaw);
                float pitch = Mth.lerp(pt, p.prevPitch, p.pitch);
                if (p.state == TrolleyPole.State.ON && p.contact != null) {
                    TrolleyPole.Way way = TrolleyPole.follow(p.contact, p.contacts(f, p.near, lim), p.near);
                    if (way != null) {
                        TrolleyPole.Contact c = way.to();
                        yaw = c.yaw() + Mth.lerp(pt, p.prevOffYaw, p.offYaw);
                        pitch = c.pitch() + Mth.lerp(pt, p.prevOffPitch, p.offPitch);
                    }
                }

                pole(be, p, s, yaw, pitch, p.prevAlong.lerp(p.along, pt), lim, ms, buffer, light);
                Vec3 ring = p.ring(yaw, pitch, p.length(lim));
                if (p.rope != null && p.rope.end != null) {
                    Player player = be.holder(p.rope);
                    rope(
                        ring,
                        player == null ? p.rope.end : f.own(player.getRopeHoldPosition(pt)),
                        Math.max(0.0, Mth.lerp(pt, p.rope.prevSlack, p.rope.slack)),
                        down,
                        s,
                        ms,
                        buffer,
                        light
                    );
                } else {
                    preview(be, p, f, ring, down, s, ms, buffer, light);
                }
            }

            ms.popPose();
        }
    }

    static void draw(PartialModel m, BlockState s, PoseStack ms, MultiBufferSource buffer, int light, int colour) {
        SuperByteBuffer b = CachedBuffers.partial(m, s).light(light);
        if (colour != 0) {
            b.color(colour);
        }

        b.renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    /** From here on a model that is 1 block long to the south, with its middle line at 8, 8, goes from one point to the other. */
    static void towards(PoseStack ms, Vec3 from, Vec3 to, float thick) {
        Vec3 d = to.subtract(from);
        ms.translate(from.x, from.y, from.z);
        ms.mulPose(Axis.YP.rotation((float)Mth.atan2(d.x, d.z)));
        ms.mulPose(Axis.XP.rotation((float)(-Mth.atan2(d.y, Math.hypot(d.x, d.z)))));
        ms.scale(thick, thick, (float)d.length());
        ms.translate(-0.5, -0.5, 0.0);
    }

    private static void pole(
        TrolleyBaseBlockEntity be,
        TrolleyPole p,
        BlockState s,
        float yaw,
        float pitch,
        Vec3 along,
        TrolleyLimits lim,
        PoseStack ms,
        MultiBufferSource buffer,
        int light
    ) {
        Vec3 pivot = p.pivot();
        double length = p.length(lim);
        double px = 0.0625;
        ms.pushPose();
        ms.translate(pivot.x, pivot.y, pivot.z);
        ms.mulPose(Axis.YP.rotationDegrees(yaw));
        ms.pushPose();
        ms.translate(-0.5, -0.5, -0.5);
        draw(ETPartials.TROLLEY_SWIVEL, s, ms, buffer, light, 0);
        ms.popPose();

        for (int side = -1; side <= 1; side++) {
            ms.pushPose();
            double[] front = side == 0 ? DAMPER_FRONT : SPRING_FRONT;
            towards(ms, new Vec3(side * 2.45, front[0], front[1]).scale(px), onPole(side * 2.45, side == 0 ? DAMPER_REAR : SPRING_REAR, pitch).scale(px), 1.0F);
            draw(side == 0 ? ETPartials.TROLLEY_DAMPER : ETPartials.TROLLEY_SPRING, s, ms, buffer, light, 0);
            ms.popPose();
        }

        ms.mulPose(Axis.XP.rotationDegrees(-pitch));
        ms.pushPose();
        ms.translate(-0.5, -0.5, -0.5);
        draw(ETPartials.TROLLEY_HOLDER, s, ms, buffer, light, 0);
        ms.popPose();
        double from = 22.0 * px;
        int tubes = Math.max(2, (int)Math.round(length - 1.5));
        double piece = (length - 0.1 - from) / tubes;

        for (int i = 0; i < tubes; i++) {
            part(ETPartials.TROLLEY_TUBE, from + piece * i, 1.0F - 0.36F * i / (tubes - 1), (float)piece, 0, s, ms, buffer, light);
        }

        int sign = be.isPlus(p.index) ? -3133400 : -13606712;
        part(ETPartials.TROLLEY_COLLAR, 34.0 * px, 1.0F, 1.0F, sign, s, ms, buffer, light);
        part(ETPartials.TROLLEY_COLLAR, length - 0.75, 0.8F, 1.0F, sign, s, ms, buffer, light);

        double joint = 48.0 * px;

        for (int i = 0; i < p.sections(); i++) {
            part(ETPartials.TROLLEY_COUPLING, joint, 1.0F, 1.0F, 0, s, ms, buffer, light);
            joint += p.section(i);
        }

        ms.pushPose();
        ms.translate(-0.5, -0.5, length - 0.4 - 0.5);
        draw(ETPartials.TROLLEY_RING, s, ms, buffer, light, 0);
        ms.popPose();
        if (TrolleyHands.isAimedAt(be, p.index)) {
            LevelRenderer.renderLineBox(ms, buffer.getBuffer(RenderType.lines()), new AABB(-0.09, -0.09, 0.5, 0.09, 0.09, length), 0.3F, 1.0F, 0.4F, 0.9F);
        }

        ms.popPose();
        Vec3 tip = p.point(yaw, pitch, length);
        ms.pushPose();
        towards(ms, tip, tip.add(along.normalize()), 1.0F);
        ms.translate(0.0, 0.0, -0.5);
        draw(ETPartials.TROLLEY_HEAD, s, ms, buffer, light, 0);
        ms.translate(0.0, -0.5 * px * p.wear, 0.0);
        draw(ETPartials.TROLLEY_INSERT, s, ms, buffer, light, 0);
        ms.popPose();
    }

    private static void part(PartialModel m, double at, float thick, float long_, int colour, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        ms.pushPose();
        ms.translate(0.0, 0.0, at);
        ms.scale(thick, thick, long_);
        ms.translate(-0.5, -0.5, 0.0);
        draw(m, s, ms, buffer, light, colour);
        ms.popPose();
    }

    private static Vec3 onPole(double x, double[] yz, float pitch) {
        double a = Math.toRadians(pitch);
        return new Vec3(x, yz[0] * Math.cos(a) + yz[1] * Math.sin(a), yz[1] * Math.cos(a) - yz[0] * Math.sin(a));
    }

    private static void rope(Vec3 a, Vec3 b, double slack, Vec3 down, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        double d = a.distanceTo(b);
        double sag = Math.max(0.03, Math.min(2.5, Math.sqrt(3.0 * d * slack / 8.0)));
        Vec3 last = a;

        for (int i = 1; i <= 14; i++) {
            double t = i / 14.0;
            Vec3 q = a.lerp(b, t).add(down.scale(4.0 * sag * t * (1.0 - t)));
            if (!(q.distanceToSqr(last) < 1.0E-8)) {
                ms.pushPose();
                towards(ms, last, q, 1.0F);
                draw(ETPartials.TROLLEY_ROPE, s, ms, buffer, light, 0);
                ms.popPose();
                last = q;
            }
        }
    }

    private static void preview(
        TrolleyBaseBlockEntity be, TrolleyPole p, Frame f, Vec3 ring, Vec3 down, BlockState s, PoseStack ms, MultiBufferSource buffer, int light
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            ItemStack stack = mc.player.getMainHandItem();
            if (stack.is(ETItems.TROLLEY_ROPE.get())) {
                TrolleyRopeItem.Start from = stack.get(ETComponents.ROPE_START.get());
                if (from != null && from.pole() == p.index && from.base().equals(be.getBlockPos())) {
                    Vec3 end = null;
                    if (mc.hitResult instanceof BlockHitResult h && h.getType() != Type.MISS) {
                        BlockPos at = h.getBlockPos();
                        int node = TrolleyRopeItem.contactAt(mc.level, at, h.getLocation());
                        if (node >= 0 && be.ropeProblem(p.index, at, node) == null) {
                            end = be.contactPoint(at, node);
                        }
                    }

                    if (end == null) {
                        end = f.own(
                            mc.player.getEyePosition(mc.getTimer().getGameTimeDeltaPartialTick(true)).add(mc.player.getViewVector(1.0F)).add(0.0, -0.35, 0.0)
                        );
                    }

                    if (ring.distanceTo(end) < 30.0) {
                        rope(ring, end, 0.15, down, s, ms, buffer, light);
                    }
                }
            }
        }
    }

    public boolean shouldRenderOffScreen(TrolleyBaseBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
