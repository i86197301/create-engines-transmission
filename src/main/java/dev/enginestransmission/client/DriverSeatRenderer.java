package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.seat.DriverSeatBlock;
import dev.enginestransmission.seat.DriverSeatBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The console at the driver's right with the reverser on it. */
public class DriverSeatRenderer extends SafeBlockEntityRenderer<DriverSeatBlockEntity> {
    public DriverSeatRenderer(Context ctx) {
    }

    @Override
    protected void renderSafe(DriverSeatBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (s.getBlock() instanceof DriverSeatBlock && s.getValue(DriverSeatBlock.REVERSER)) {
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90 * ((s.getValue(DriverSeatBlock.FACING).get2DDataValue() + 2) % 4)));
            ms.translate(-0.5, 0.0, -0.5);
            draw(ETPartials.SEAT_CONSOLE, s, ms, buffer, light);
            Vec3 at = DriverSeatBlock.REVERSER_AT;
            ms.translate(at.x / 16.0, at.y / 16.0, at.z / 16.0);
            // On the desk the driver looks along the model, on the seat against it.
            ms.mulPose(Axis.YP.rotationDegrees(180.0F));
            ms.pushPose();
            ms.translate(-0.5, 0.0, -0.5);
            draw(ETPartials.DESK.get(DeskBlock.Instrument.REVERSER), s, ms, buffer, light);
            ms.popPose();
            if (!be.reverser.keyOut()) {
                double[] o = DeskBlock.Instrument.REVERSER.pivot();
                ms.translate(o[0] / 16.0, o[1] / 16.0, o[2] / 16.0);
                ms.mulPose(Axis.YP.rotationDegrees(50.0F * Mth.lerp(pt, be.reverser.prev, be.reverser.shown)));
                ms.translate(-0.5, 0.0, -0.5);
                draw(ETPartials.DESK_MOVING.get(DeskBlock.Instrument.REVERSER), s, ms, buffer, light);
            }

            ms.popPose();
        }
    }

    private static void draw(PartialModel m, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        CachedBuffers.partial(m, s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
