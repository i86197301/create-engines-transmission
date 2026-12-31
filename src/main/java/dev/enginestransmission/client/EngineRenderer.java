package dev.enginestransmission.client;

import dev.enginestransmission.engine.Turbines;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import dev.enginestransmission.engine.EngineBlock;
import dev.enginestransmission.engine.EngineBlockEntity;
import dev.enginestransmission.engine.EngineMounts;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class EngineRenderer extends SafeBlockEntityRenderer<EngineBlockEntity> {
    private static final double KEY_Y = 1.6;

    public EngineRenderer(Context ctx) {
    }

    protected void renderSafe(EngineBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (state.getBlock() instanceof EngineBlock block) {
            if (state.getValue(EngineBlock.CELL) == 0) {
                mounts(be, block, state, partialTicks, ms, buffer, light);
            }

            if (be.isController() && be.turbine() > 0) {
                turbines(be, block, state, ms, buffer, light);
            }

            for (Direction face : new Direction[]{state.getValue(EngineBlock.FACING), EngineBlock.back(state)}) {
                if (block.isShaftEnd(state, face)) {
                    boolean joined = face == state.getValue(EngineBlock.FACING)
                        ? state.getValue(EngineBlock.FRONT_JOINED)
                        : state.getValue(EngineBlock.REAR_JOINED);
                    if (!joined || block.type.industrial) {
                        SuperByteBuffer shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, face);
                        KineticBlockEntityRenderer.standardKineticRotationTransform(shaft, be, light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
                    }
                }
            }
        }
    }

    private static void mounts(EngineBlockEntity be, EngineBlock block, BlockState state, float pt, PoseStack ms, MultiBufferSource buffer, int light) {
        EngineMounts m = be.mounts;
        if (m.hasLock()) {
            int turns = (state.getValue(EngineBlock.FACING).get2DDataValue() + 2) % 4;
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90 * turns));
            ms.translate(-0.5, 0.0, -0.5);
            EngineMounts.Spot s = EngineMounts.lock(block.type);
            if (s != null) {
                int l = light(be, state, s, light);
                ms.pushPose();
                onto(ms, s);
                CachedBuffers.partial(ETPartials.ENGINE_LOCK, state).<SuperByteBuffer>light(l).renderInto(ms, buffer.getBuffer(RenderType.solid()));
                LockRenderer.key(m.lock, state, 8.0, 1.6, 8.0, pt, ms, buffer, l);
                ms.popPose();
            }

            ms.popPose();
        }
    }

    /** The controller is the last block of the engine, the places count from its front. */
    private static void turbines(EngineBlockEntity be, EngineBlock block, BlockState state, PoseStack ms, MultiBufferSource buffer, int light) {
        Direction facing = state.getValue(EngineBlock.FACING);
        double front = 16.0 * state.getValue(EngineBlock.CELL);
        ms.pushPose();
        ms.translate(0.5, 0.0, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(-90 * ((facing.get2DDataValue() + 2) % 4)));
        ms.translate(-0.5, 0.0, -0.5);

        int mk = be.turbine();
        // Not so fast that the blades would seem to stand still.
        float turn = AnimationTickHolder.getRenderTime() * Mth.clamp(be.getSpeed() * 0.12F, -20.0F, 20.0F) % 360.0F;

        for (Turbines.Spot s : Turbines.spots(block.type, mk)) {
            int l = light;
            if (be.getLevel() != null) {
                // A small engine takes the light of its own blocks: there may be a wall right beside it.
                double x = block.type.big ? s.x() : Math.clamp(s.x(), 0.1, 15.9);
                double y = block.type.big ? s.y() + 0.5 * s.height() : Math.min(s.y(), 15.9);
                Vec3 p = EngineBlock.toBlock(x, y, s.z() - front, facing);
                l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(p.add(Vec3.atLowerCornerOf(be.getBlockPos()))));
            }

            ms.pushPose();
            ms.translate(s.x() / 16.0, s.y() / 16.0, (s.z() - front) / 16.0);
            float wide = s.radius() / 8.0F;
            ms.pushPose();
            ms.scale(wide, s.foot(), wide);
            CachedBuffers.partial(ETPartials.TURBINE_FOOT, state).<SuperByteBuffer>light(l).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            ms.popPose();
            ms.scale(wide, s.height(), wide);
            CachedBuffers.partial(ETPartials.TURBINES.get(mk - 1), state).<SuperByteBuffer>light(l).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            ms.mulPose(Axis.YP.rotationDegrees(turn));
            CachedBuffers.partial(ETPartials.TURBINE_BLADES.get(mk - 1), state).<SuperByteBuffer>light(l).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            ms.popPose();
        }

        ms.popPose();
    }

    private static void onto(PoseStack ms, EngineMounts.Spot s) {
        ms.translate(s.x() / 16.0, s.y() / 16.0, s.z() / 16.0);
        switch (s.way()) {
            case LEFT:
                ms.mulPose(Axis.ZP.rotationDegrees(90.0F));
                break;
            case RIGHT:
                ms.mulPose(Axis.ZP.rotationDegrees(-90.0F));
        }

        ms.scale(s.scale(), s.scale(), s.scale());
        ms.translate(-0.5, 0.0, -0.5);
    }

    private static int light(EngineBlockEntity be, BlockState state, EngineMounts.Spot s, int light) {
        if (be.getLevel() == null) {
            return light;
        }

        double out = 2.0;
        Vec3 p = EngineBlock.toBlock(
            s.x() + (s.way() == EngineMounts.Way.LEFT ? -out : (s.way() == EngineMounts.Way.RIGHT ? out : 0.0)),
            s.y() + (s.way() == EngineMounts.Way.UP ? out : 0.0),
            s.z(),
            state.getValue(EngineBlock.FACING)
        );
        return LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(p.add(Vec3.atLowerCornerOf(be.getBlockPos()))));
    }

    public AABB getRenderBoundingBox(EngineBlockEntity be) {
        return super.getRenderBoundingBox(be).inflate(be.turbine() > 0 ? be.engineType().length() + 1.0 : (be.engineType().industrial ? 2.5 : 1.0));
    }
}
