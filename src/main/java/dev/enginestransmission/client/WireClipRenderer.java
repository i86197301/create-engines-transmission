package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.enginestransmission.wire.WireClipBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction.Axis;

public class WireClipRenderer extends SafeBlockEntityRenderer<WireClipBlockEntity> {
    public WireClipRenderer(Context ctx) {
    }

    protected void renderSafe(WireClipBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        for (WireClipBlockEntity.Point p : be.points().values()) {
            ms.pushPose();
            ms.translate(p.at().x, p.at().y, p.at().z);
            if (p.other() == null) {
                ms.mulPose(p.face().getRotation());
            } else if (p.face().getAxis() != Axis.X && p.other().getAxis() != Axis.X) {
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90.0F));
            } else if (p.face().getAxis() != Axis.Y && p.other().getAxis() != Axis.Y) {
                ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
            }

            ms.translate(-0.5, -0.5, -0.5);
            CachedBuffers.partial(p.other() == null ? ETPartials.WIRE_CLIP : ETPartials.WIRE_CORNER, be.getBlockState())
                .<SuperByteBuffer>light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            ms.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
