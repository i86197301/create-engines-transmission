package dev.enginestransmission.compat.offroad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.client.ETPartials;
import dev.enginestransmission.compat.SteeringHub;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

/** Draws what the mod's wheel mounts have more than the usual one: what turns the wheel aside, and the motor. */
public class MountRenderer extends WheelMountRenderer {
    private static final PartialModel ARMS = part("hub_arms");
    private static final PartialModel BARREL = part("cylinder");
    private static final PartialModel ROD = part("cylinder_rod");
    private static final PartialModel MOTOR = part("hub_motor");
    private static final PartialModel ROTOR = part("hub_rotor");
    private static final double PIN_Z = -4.0;
    private static final double ARM_X = 6.2;
    private static final double ARM_OUT = 4.6;
    private static final double ARM_Y = 12.3;
    private static final double EYE_X = 7.0;
    private static final double EYE_Y = 10.0;
    private static final double EYE_Z = -0.3;
    private static final double BARREL_LONG = 4.0;

    public MountRenderer(Context context) {
        super(context);
    }

    private static PartialModel part(String name) {
        return PartialModel.of(EnginesTransmission.rl("block/vehicle/" + name));
    }

    public static void init() {
    }

    public static void register(RegisterRenderers event) {
        event.registerBlockEntityRenderer(SteeredMounts.TYPE.get(), MountRenderer::new);
        event.registerBlockEntityRenderer(MotorMounts.TYPE.get(), MountRenderer::new);
        event.registerBlockEntityRenderer(MotorMounts.STEERED_TYPE.get(), MountRenderer::new);
        event.registerBlockEntityRenderer(DoubleMounts.TYPE.get(), DoubleMountRenderer::new);
        event.registerBlockEntityRenderer(DoubleMounts.MOTOR_TYPE.get(), DoubleMountRenderer::new);
        event.registerBlockEntityRenderer(DoubleMounts.STEERED_TYPE.get(), DoubleMountRenderer::new);
    }

    @Override
    protected void renderSafe(WheelMountBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, pt, ms, buffer, light, overlay);
        if (be instanceof WiredMountBlockEntity mount) {
            wheel(be, mount.yaw(pt), be instanceof SteeringHub, be instanceof MotorMount, pt, ms, buffer, light);
            if (be instanceof SteeringHub) {
                BlockState s = be.getBlockState();
                ms.pushPose();
                turn(s.getValue(WheelMountBlock.HORIZONTAL_FACING), ms);
                eye(s, ms, buffer, light);
                // The other eye is on top.
                ms.translate(0.5, 0.0, 0.9);
                ms.mulPose(Axis.XP.rotationDegrees(-90.0F));
                ms.translate(-0.5, -0.5, 0.0);
                draw(ETPartials.CABLE_SOCKET, s, ms, buffer, light);
                ms.popPose();
            }
        }
    }

    /** From here on this side of the block is the north one. */
    private static void turn(Direction side, PoseStack ms) {
        ms.translate(0.5, 0.0, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(180.0F - side.toYRot()));
        ms.translate(-0.5, 0.0, -0.5);
    }

    /** An eye for the steering cable on the south side, above the shaft. */
    private static void eye(BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        ms.pushPose();
        ms.translate(0.0, 0.3125, 0.0);
        draw(ETPartials.CABLE_SOCKET, s, ms, buffer, light);
        ms.popPose();
    }

    /** An eye on this side of the block. */
    static void eye(Direction side, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        ms.pushPose();
        turn(side.getOpposite(), ms);
        eye(s, ms, buffer, light);
        ms.popPose();
    }

    /** What turns the wheel of this mount aside, and its motor. */
    static void wheel(
        WheelMountBlockEntity be, double yaw, boolean steered, boolean motor, float pt, PoseStack ms, MultiBufferSource buffer, int light
    ) {
        BlockState s = be.getBlockState();
        Direction facing = s.getValue(WheelMountBlock.HORIZONTAL_FACING);
        double down = be.getLerpedExtension(pt) * 16.0;
        ms.pushPose();
        turn(facing, ms);
        // What moves together with the wheel, up and down and aside.
        ms.pushPose();
        ms.translate(0.5, -down / 16.0, -0.25);
        ms.mulPose(Axis.YP.rotation((float)yaw));
        ms.translate(-0.5, 0.0, -0.5);
        if (steered) {
            draw(ARMS, s, ms, buffer, light);
        }

        if (motor) {
            draw(MOTOR, s, ms, buffer, light);
            boolean straight = facing == Direction.EAST || facing == Direction.NORTH;
            ms.translate(0.5, 0.5, 0.0);
            ms.mulPose(Axis.ZP.rotation(be.getLerpedAngle(pt) * (straight ? 1.0F : -1.0F)));
            ms.translate(-0.5, -0.5, 0.0);
            draw(ROTOR, s, ms, buffer, light);
        }

        ms.popPose();
        if (steered) {
            cylinders(yaw, down, s, ms, buffer, light);
        }

        ms.popPose();
    }

    private static void cylinders(double yaw, double down, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);

        for (int side = -1; side <= 1; side += 2) {
            double x = side * ARM_X;
            double z = -ARM_OUT;
            Vec3 eye = new Vec3(8.0 + side * EYE_X, EYE_Y, EYE_Z).scale(0.0625);
            Vec3 end = new Vec3(8.0 + x * cos + z * sin, ARM_Y - down, PIN_Z - x * sin + z * cos).scale(0.0625);
            Vec3 d = end.subtract(eye);
            ms.pushPose();
            ms.translate(eye.x, eye.y, eye.z);
            ms.mulPose(Axis.YP.rotation((float)Mth.atan2(d.x, d.z)));
            ms.mulPose(Axis.XP.rotation((float)(-Mth.atan2(d.y, Math.hypot(d.x, d.z)))));
            ms.translate(-0.5, -0.5, 0.0);
            draw(BARREL, s, ms, buffer, light);
            double rod = d.length() - (BARREL_LONG - 1.0) / 16.0;
            if (rod > 0.01) {
                ms.translate(0.0, 0.0, (BARREL_LONG - 1.0) / 16.0);
                ms.scale(1.0F, 1.0F, (float)rod);
                draw(ROD, s, ms, buffer, light);
            }

            ms.popPose();
        }
    }

    private static void draw(PartialModel m, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        CachedBuffers.partial(m, s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
    }
}
