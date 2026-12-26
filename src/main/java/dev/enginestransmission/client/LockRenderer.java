package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.enginestransmission.lock.IgnitionLockBlock;
import dev.enginestransmission.lock.IgnitionLockBlockEntity;
import dev.enginestransmission.lock.IgnitionSwitch;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

public class LockRenderer extends SafeBlockEntityRenderer<IgnitionLockBlockEntity> {
    private static final double KEY_Y = 4.3;

    public LockRenderer(Context ctx) {
    }

    protected void renderSafe(IgnitionLockBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (s.getBlock() instanceof IgnitionLockBlock) {
            AttachFace face = s.getValue(IgnitionLockBlock.FACE);
            int turns = (s.getValue(IgnitionLockBlock.FACING).get2DDataValue() + 2) % 4 + (face == AttachFace.CEILING ? 2 : 0);
            ms.pushPose();
            ms.translate(0.5, 0.5, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90 * turns));
            ms.mulPose(Axis.XP.rotationDegrees(face == AttachFace.WALL ? -90.0F : (face == AttachFace.CEILING ? -180.0F : 0.0F)));
            ms.translate(-0.5, -0.5, -0.5);
            key(be.lock, s, 8.0, 4.3, 8.0, pt, ms, buffer, light);
            ms.popPose();
        }
    }

    static void key(IgnitionSwitch lock, BlockState s, double x, double y, double z, float pt, PoseStack ms, MultiBufferSource buffer, int light) {
        if (!lock.keyOut()) {
            ms.pushPose();
            ms.translate(x / 16.0, y / 16.0, z / 16.0);
            ms.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(pt, lock.prev, lock.shown)));
            ms.translate(-0.5, 0.0, -0.5);
            CachedBuffers.partial(ETPartials.KEY, s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            ms.popPose();
        }
    }
}
