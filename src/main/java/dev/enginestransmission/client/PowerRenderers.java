package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.power.GeneratorBlockEntity;
import dev.enginestransmission.power.PowerShaftBlockEntity;
import dev.enginestransmission.power.ReducerBlockEntity;
import dev.enginestransmission.power.TurningBlockEntity;
import java.util.Arrays;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.block.state.BlockState;

/** Whatever turns on the mod's own shaft line. */
public final class PowerRenderers {
    private PowerRenderers() {
    }

    private static final int BLUR = 4;
    /** The shaft has four sides. */
    private static final float SHAFT_STEP = 90.0F / BLUR;
    /** There is a magnet every 45 degrees. */
    private static final float PLATE_STEP = 45.0F / BLUR;
    /** Which eighth of the turn each next magnet takes, as in the models with several of them. */
    private static final int[] PLACES = new int[]{0, 4, 2, 6, 1, 5, 3, 7};

    /** At the mod's own speed one sees no single shaft any more: it is drawn some times, each turned a step further, which makes it round. */
    private static void fast(
        PartialModel model, BlockState state, Direction to, float rpm, float angle, float step, int light, PoseStack ms, MultiBufferSource buffer
    ) {
        for (int i = 0; i < (TurningBlockEntity.blurred(rpm) ? BLUR : 1); i++) {
            turned(model, state, to, angle + i * step, 1.0F - 0.002F * i, light, ms, buffer);
        }
    }

    /** The models lie along z, with the front to the north. */
    private static void turned(PartialModel model, BlockState state, Direction to, float angle, float size, int light, PoseStack ms, MultiBufferSource buffer) {
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        switch (to) {
            case SOUTH -> ms.mulPose(Axis.YP.rotationDegrees(180.0F));
            case WEST -> ms.mulPose(Axis.YP.rotationDegrees(90.0F));
            case EAST -> ms.mulPose(Axis.YP.rotationDegrees(-90.0F));
            case UP -> ms.mulPose(Axis.XP.rotationDegrees(90.0F));
            case DOWN -> ms.mulPose(Axis.XP.rotationDegrees(-90.0F));
            default -> {
            }
        }

        // The angle is counted around the positive way of the axis, the model looks along its own north.
        ms.mulPose(Axis.ZP.rotationDegrees(to.getAxisDirection() == AxisDirection.POSITIVE ? -angle : angle));
        ms.scale(size, size, size);
        ms.translate(-0.5, -0.5, -0.5);
        CachedBuffers.partial(model, state).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
        ms.popPose();
    }

    public static class Shaft extends SafeBlockEntityRenderer<PowerShaftBlockEntity> {
        public Shaft(Context ctx) {
        }

        @Override
        protected void renderSafe(PowerShaftBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            Direction to = Direction.fromAxisAndDirection(be.axis(), AxisDirection.NEGATIVE);
            fast(ETPartials.POWER_SHAFT, be.getBlockState(), to, be.rpm(), be.angle(), SHAFT_STEP, light, ms, buffer);
            int[] grades = be.grades();
            if (grades.length > 0 && Arrays.stream(grades).allMatch(g -> g == grades[0])) {
                PartialModel plates = ETPartials.ROTOR_MAGNETS.get(grades[0] - 1).get(grades.length - 1);
                fast(plates, be.getBlockState(), to, be.rpm(), be.angle(), PLATE_STEP, light, ms, buffer);
            } else {
                for (int i = 0; i < grades.length; i++) {
                    PartialModel plate = ETPartials.ROTOR_MAGNETS.get(grades[i] - 1).get(0);
                    fast(plate, be.getBlockState(), to, be.rpm(), be.angle() + 45.0F * PLACES[i], PLATE_STEP, light, ms, buffer);
                }
            }
        }
    }

    public static class Generator extends SafeBlockEntityRenderer<GeneratorBlockEntity> {
        public Generator(Context ctx) {
        }

        @Override
        protected void renderSafe(GeneratorBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            Direction to = Direction.fromAxisAndDirection(be.axis(), AxisDirection.NEGATIVE);
            fast(ETPartials.POWER_SHAFT, be.getBlockState(), to, be.rpm(), be.angle(), SHAFT_STEP, light, ms, buffer);
        }
    }

    public static class Reducer extends SafeBlockEntityRenderer<ReducerBlockEntity> {
        public Reducer(Context ctx) {
        }

        @Override
        protected void renderSafe(ReducerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            BlockState state = be.getBlockState();
            SuperByteBuffer in = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, be.out().getOpposite());
            KineticBlockEntityRenderer.standardKineticRotationTransform(in, be, light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            fast(ETPartials.POWER_SHAFT_HALF, state, be.out(), be.frontRpm(), be.angle(), SHAFT_STEP, light, ms, buffer);
        }
    }
}
