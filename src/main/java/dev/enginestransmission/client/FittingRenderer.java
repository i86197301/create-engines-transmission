package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.enginestransmission.trolley.FittingBlockEntity;
import dev.enginestransmission.trolley.SwitchBlock;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public class FittingRenderer extends SafeBlockEntityRenderer<FittingBlockEntity> {
    public FittingRenderer(Context ctx) {
    }

    protected void renderSafe(FittingBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (be.anchor() != null) {
            SupportRenderer.render(be.anchor(), s, ms, buffer, light);
        }

        if (s.getBlock() instanceof SwitchBlock sw) {
            SwitchBlock.Kind var19 = s.getValue(SwitchBlock.KIND);
            int length = sw.length();
            float frog = var19 == SwitchBlock.Kind.BOTH ? 2.0F + 1.4F * length : 3.0F + 2.0F * length;
            float set = be.tongue(pt);
            float left = Mth.lerp(set, var19 == SwitchBlock.Kind.RIGHT ? 0.0F : 1.0F, var19 == SwitchBlock.Kind.LEFT ? 0.0F : -1.0F);
            VertexConsumer vb = buffer.getBuffer(RenderType.cutout());
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-be.fitting().angle()));
            ms.translate(-0.5, 0.0, -0.5);

            for (int x : new int[]{4, 12}) {
                ms.pushPose();
                ms.translate(x / 16.0F, 0.5, 0.96875);
                ms.mulPose(Axis.YP.rotation((float)Math.atan2(left, length)));
                ms.scale(1.0F, 1.0F, 0.65F * frog / 16.0F);
                ms.translate(-0.5, -0.5, -0.5);
                CachedBuffers.partial(ETPartials.LINE_TONGUE, s).<SuperByteBuffer>light(light).renderInto(ms, vb);
                ms.popPose();
            }

            ms.translate(0.5, 0.53125, (14.9 - Math.min(6.5, frog * 0.9) / 2.0) / 16.0);
            ms.mulPose(Axis.YP.rotationDegrees(50.0F * left));
            ms.translate(-0.5, -0.5, -0.5);
            CachedBuffers.partial(ETPartials.LINE_ARROW, s).<SuperByteBuffer>light(15728880).renderInto(ms, vb);
            ms.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
