package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.trolley.LineAnchor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The arm of a line support: from above its beam to the pole or the wall, with a tie rod over it, or a rod straight up to the ceiling. */
final class SupportRenderer {
    /** How far the arm goes on past the middle of the support, blocks. */
    private static final double PAST = 0.42;
    /** How much higher than the arm its tie rod is fixed, blocks. */
    private static final double TIE = 0.65;

    private SupportRenderer() {
    }

    static void render(LineAnchor a, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        Vec3 beam = new Vec3(0.5, LineAnchor.LOW, 0.5);
        if (a.kind() == LineAnchor.Kind.CEILING) {
            part(ETPartials.LINE_ARM, beam, a.to(), 1.0F, s, ms, buffer, light);
            end(ETPartials.LINE_FLANGE, a.to(), new Vec3(0.0, 1.0, 0.0), 1.0F, s, ms, buffer, light);
            return;
        }

        Vec3 over = new Vec3(0.5, a.to().y, 0.5);
        Vec3 out = a.to().subtract(over).normalize();
        Vec3 tip = over.subtract(out.scale(PAST));
        part(ETPartials.LINE_ARM, tip, a.to(), 1.0F, s, ms, buffer, light);
        end(ETPartials.LINE_ARM_END, tip, out.reverse(), 1.0F, s, ms, buffer, light);
        end(ETPartials.LINE_FLANGE, a.to(), out, 1.0F, s, ms, buffer, light);
        if (a.high()) {
            part(ETPartials.LINE_ARM, beam, over, 0.8F, s, ms, buffer, light);
            if (a.length() > 1.2) {
                Vec3 up = a.to().add(0.0, TIE, 0.0);
                part(ETPartials.LINE_DROPPER, up, over.lerp(a.to(), 0.3), 1.6F, s, ms, buffer, light);
                end(ETPartials.LINE_FLANGE, up, out, 0.7F, s, ms, buffer, light);
            }
        }
    }

    static void part(PartialModel m, Vec3 from, Vec3 to, float thick, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        ms.pushPose();
        TrolleyRenderer.towards(ms, from, to, thick);
        TrolleyRenderer.draw(m, s, ms, buffer, light, 0);
        ms.popPose();
    }

    /** A part of a fixed size at the end of a rod that comes this way. */
    private static void end(PartialModel m, Vec3 at, Vec3 way, float size, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        ms.pushPose();
        TrolleyRenderer.towards(ms, at, at.add(way), 1.0F);
        ms.translate(0.5, 0.5, 0.0);
        ms.scale(size, size, size);
        ms.translate(-0.5, -0.5, 0.0);
        TrolleyRenderer.draw(m, s, ms, buffer, light, 0);
        ms.popPose();
    }
}
