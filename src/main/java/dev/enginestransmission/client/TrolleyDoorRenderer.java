package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlockEntity;
import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorRenderer;
import dev.enginestransmission.door.TrolleyDoorBlock;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** The folding door and its two contacts, which stay on the hinge edge while the door moves. */
public class TrolleyDoorRenderer extends SlidingDoorRenderer {
    public TrolleyDoorRenderer(Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(SlidingDoorBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, pt, ms, buffer, light, overlay);
        BlockState s = be.getBlockState();
        if (s.getBlock() instanceof TrolleyDoorBlock) {
            double z = s.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? TrolleyDoorBlock.CONTACT_Z : 16.0 - TrolleyDoorBlock.CONTACT_Z;
            ms.pushPose();
            ms.translate(0.5, 1.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90.0F * TrolleyDoorBlock.quarters(s)));
            ms.translate(TrolleyDoorBlock.CONTACT_X / 16.0 - 0.5, 0.0, z / 16.0 - 0.5);

            for (boolean plus : new boolean[]{true, false}) {
                ms.pushPose();
                ms.translate(-0.5, (plus ? TrolleyDoorBlock.PLUS_Y : TrolleyDoorBlock.MINUS_Y) / 16.0 - 0.5, -0.5);
                CachedBuffers.partial(plus ? ETPartials.DOOR_PLUS : ETPartials.DOOR_MINUS, s)
                    .<SuperByteBuffer>light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
                ms.popPose();
            }

            ms.popPose();
        }
    }
}
