package dev.enginestransmission.client;

import com.george_vi.electroenergetics.CEEPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.enginestransmission.panel.BreakerPanelBlock;
import dev.enginestransmission.panel.BreakerPanelBlockEntity;
import dev.enginestransmission.panel.PanelState;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class BreakerPanelRenderer extends SafeBlockEntityRenderer<BreakerPanelBlockEntity> {
    private static final int[] BUS_COLOUR = new int[]{16777215, 9132587, 3684408, 11579568, 3960008};

    public BreakerPanelRenderer(Context ctx) {
    }

    protected void renderSafe(BreakerPanelBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (state.hasProperty(BreakerPanelBlock.FACING)) {
            Direction facing = state.getValue(BreakerPanelBlock.FACING);
            float rot = -facing.toYRot() + 180.0F;
            PanelState s = be.state();
            VertexConsumer solid = buffer.getBuffer(RenderType.solid());
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(rot));
            ms.translate(-0.5, 0.0, -0.5);

            for (int k = 0; k < 4; k++) {
                PanelState.Module m = s.modules[k];
                if (m.present()) {
                    ms.pushPose();
                    ms.translate((10 - 4 * k) / 16.0F, 0.0F, 0.0F);
                    CachedBuffers.partial(m.closed ? CEEPartialModels.PANEL_ATTACHMENT_MCB_CLOSED : CEEPartialModels.PANEL_ATTACHMENT_MCB_OPEN, state)
                        .<SuperByteBuffer>light(light)
                        .renderInto(ms, solid);
                    ms.popPose();
                    ms.pushPose();
                    ms.translate((12 - 4 * k) / 16.0F, 0.0F, 0.0F);
                    if (k < 3 && m.linkRight) {
                        ms.pushPose();
                        ms.translate(-0.25F, m.closed ? 0.0F : -0.125F, 0.0F);
                        CachedBuffers.partial(ETPartials.PANEL_TIE, state).<SuperByteBuffer>light(light).renderInto(ms, solid);
                        ms.popPose();
                    }

                    if (m.bus > 0) {
                        int c = BUS_COLOUR[m.bus];
                        CachedBuffers.partial(ETPartials.PANEL_BUS_STRAP, state)
                            .<SuperByteBuffer>color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, 255)
                            .<SuperByteBuffer>light(light)
                            .renderInto(ms, solid);
                    }

                    ms.popPose();
                }
            }

            ms.popPose();
        }
    }
}
