package dev.enginestransmission.compat.offroad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import dev.enginestransmission.compat.SteeringHub;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Draws both wheels of a double mount, each with its half of the shaft: the wheels look opposite ways, so their right-hand halves make a whole one. */
public class DoubleMountRenderer extends WheelMountRenderer {
    public DoubleMountRenderer(Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(WheelMountBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, pt, ms, buffer, light, overlay);
        if (be instanceof DoubleMountBlockEntity mount) {
            super.renderSafe(mount.far(), pt, ms, buffer, light, overlay);
            boolean steered = be instanceof SteeringHub;
            boolean motor = be instanceof MotorMount;
            if (steered || motor) {
                MountRenderer.wheel(mount, mount.yaw(pt), steered, motor, pt, ms, buffer, light);
                MountRenderer.wheel(mount.far(), mount.far().yaw(pt), steered, motor, pt, ms, buffer, light);
            }

            if (steered) {
                BlockState s = be.getBlockState();
                Direction side = s.getValue(WheelMountBlock.HORIZONTAL_FACING).getClockWise();
                MountRenderer.eye(side, s, ms, buffer, light);
                MountRenderer.eye(side.getOpposite(), s, ms, buffer, light);
            }
        }
    }

    @Override
    protected SuperByteBuffer getRotatedModel(WheelMountBlockEntity be, BlockState state) {
        return CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, state.getValue(WheelMountBlock.HORIZONTAL_FACING).getClockWise());
    }
}
