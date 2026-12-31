package dev.enginestransmission.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.george_vi.electroenergetics.CEETags;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.cable.ThrottleCable;
import dev.enginestransmission.desk.DeskBlock;
import dev.enginestransmission.desk.DeskBlockEntity;
import dev.enginestransmission.desk.DeskGeometry;
import dev.enginestransmission.desk.PixelSnap;
import dev.enginestransmission.desk.Placed;
import dev.enginestransmission.electric.Wiring;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public class DeskRenderer extends SafeBlockEntityRenderer<DeskBlockEntity> {
    private static final ResourceLocation RED = ResourceLocation.withDefaultNamespace("block/red_concrete");
    private static final int DARK = -15724528;
    /** The numbers on the gauges are drawn for one no further than that, blocks. */
    private static final float NUMBERS_SEEN = 5.0F;
    /** How far from the middle of a gauge its numbers are, pixels. */
    private static final double NUMBERS = 1.45;
    private static final int[][] FACES = new int[][]{{0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}};
    private static final int[][] EDGES = new int[][]{{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    /** The instruments of a desk further than that are not drawn, only the desk itself. */
    private static final float INSTRUMENTS_SEEN = 64.0F;
    /** How big the gauges of Electroenergetics are here; the levers for the motors. */
    private static final float GAUGE = 0.8F;
    private static final float LEVER = EnginesTransmission.AERONAUTICS ? 0.36F : 0.5F;
    /** How much of the panel is to be seen: it goes away while something is held that is put on it or hooked up inside. */
    private static float cover = 1.0F;
    private static float prevCover = 1.0F;

    public DeskRenderer(Context ctx) {
    }

    static void tick() {
        prevCover = cover;
        cover = Mth.clamp(cover + (seeThrough() ? -0.3F : 0.3F), 0.0F, 1.0F);
    }

    private static boolean seeThrough() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) {
            return false;
        }

        if (held() != null || ThrottleCable.holdingCable(player.level())) {
            return true;
        }

        for (InteractionHand h : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(h);
            if (Wiring.isWireItem(stack) || stack.is(CEETags.WIRE_SPOOLS) || stack.is(CEETags.SEE_NODE_DATA)) {
                return true;
            }
        }

        return false;
    }

    /** The panel is drawn here and not with the block, so a desk far away must be drawn here too. */
    @Override
    public int getViewDistance() {
        return 256;
    }

    protected void renderSafe(DeskBlockEntity be, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (s.getBlock() instanceof DeskBlock) {
            ms.pushPose();
            ms.translate(0.5, 0.0, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(-90 * ((s.getValue(DeskBlock.FACING).get2DDataValue() + 2) % 4)));
            ms.translate(-0.5, 0.0, -0.5);

            float shown = Mth.lerp(pt, prevCover, cover);
            int joined = (s.getValue(DeskBlock.JOINED_LEFT) ? 1 : 0) + (s.getValue(DeskBlock.JOINED_RIGHT) ? 2 : 0);
            if (within(ms, INSTRUMENTS_SEEN)) {
                for (Placed p : be.items()) {
                    ms.pushPose();
                    onto(ms, p.kind.surface, p.u, p.v);
                    instrument(be, p, s, pt, ms, buffer, light, overlay);
                    ms.popPose();
                }

                if (shown < 1.0F) {
                    CachedBuffers.partial(ETPartials.DESK_INSIDES.get(joined), s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
                }

                contacts(be, s, shown < 1.0F, ms, buffer, light);
            } else {
                shown = 1.0F;
            }

            if (shown > 0.0F) {
                CachedBuffers.partial(ETPartials.DESK_COVERS.get(joined), s)
                    .<SuperByteBuffer>light(light)
                    .<SuperByteBuffer>color(255, 255, 255, (int)(shown * 255.0F))
                    .renderInto(ms, buffer.getBuffer(shown < 1.0F ? RenderType.translucent() : RenderType.solid()));
            }

            preview(be, ms, buffer);
            ms.popPose();
        }
    }

    /** By each instrument its contacts; those below the panel only while it is open. */
    private static void contacts(DeskBlockEntity be, BlockState s, boolean open, PoseStack ms, MultiBufferSource buffer, int light) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        for (DeskBlock.Stud c : be.studs()) {
            boolean front = c.item().kind.surface == DeskGeometry.Surface.FRONT;
            if (open || front) {
                ms.pushPose();
                onto(ms, c.item().kind.surface, c.u(), c.v());
                ms.translate(0.0, c.h() / 16.0, 0.0);
                ms.mulPose(Axis.XP.rotationDegrees(-90.0F));
                ms.translate(-0.5, -0.5, -1.0);
                if (c.isCable()) {
                    CachedBuffers.partial(front ? ETPartials.CABLE_SOCKET : ETPartials.CABLE_EYE, s).<SuperByteBuffer>light(light).renderInto(ms, vc);
                } else {
                    CachedBuffers.partial(ETPartials.STUD_BASE, s).<SuperByteBuffer>light(light).renderInto(ms, vc);
                    CachedBuffers.partial(ETPartials.STUD_PIN, s).<SuperByteBuffer>light(light).<SuperByteBuffer>color(c.colour()).renderInto(ms, vc);
                }

                ms.popPose();
            }
        }
    }

    private static void onto(PoseStack ms, DeskGeometry.Surface f, double u, double v) {
        switch (f) {
            case PANEL:
                ms.translate(0.0, 0.5625, 0.1875);
                ms.mulPose(Axis.XP.rotationDegrees(-22.5F));
                ms.translate(u / 16.0, 0.0, (v - 3.0) / 16.0);
                break;
            case FRONT:
                ms.translate(u / 16.0, v / 16.0, 0.1875);
                ms.mulPose(Axis.XP.rotationDegrees(-90.0F));
        }
    }

    private static void move(PoseStack ms, DeskBlock.Instrument kind, DeskGeometry.Motion m) {
        double[] o = kind.pivot();
        ms.translate(o[0] / 16.0, (o[1] + m.lift()) / 16.0, o[2] / 16.0);
        ms.mulPose((m.axis() == 0 ? Axis.XP : (m.axis() == 1 ? Axis.YP : Axis.ZP)).rotationDegrees(m.degrees()));
    }

    private static void model(PoseStack ms, DeskBlock.Instrument kind) {
        if (kind.ceeFrame()) {
            ms.mulPose(Axis.XP.rotationDegrees(90.0F));
            ms.translate(-0.5, -0.5, 0.0);
        } else {
            ms.translate(-0.5, 0.0, -0.5);
        }
    }

    /** A gauge of Electroenergetics, stood as in its electrical panel; f: where the needle is, 0 to 1; most: the end of the scale. */
    private static void gauge(Placed p, float f, float most, String unit, BlockState s, PoseStack ms, MultiBufferSource buffer, int light) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        ms.pushPose();
        ms.scale(GAUGE, GAUGE, GAUGE);
        ms.mulPose(Axis.XP.rotationDegrees(90.0F));
        ms.translate(-0.3125, -0.5, -0.625);
        CachedBuffers.partial(ETPartials.DESK.get(p.kind), s).<SuperByteBuffer>light(light).renderInto(ms, vc);
        ms.translate(0.21875, 0.40625, 0.546875);
        ms.mulPose(Axis.ZP.rotationDegrees(90.0F * Mth.clamp(f, 0.0F, 1.03F)));
        CachedBuffers.partial(ETPartials.DIAL, s).<SuperByteBuffer>light(light).renderInto(ms, vc);
        ms.popPose();
        if (near(ms)) {
            String end = Math.round(most) + " " + I18n.get("create_engines_transmission.desk.gauge." + unit);
            text(end, 0.0, 0.83, -2.0, Math.min(0.09, 4.4 / Minecraft.getInstance().font.width(end)), -1, ms, buffer, light);
        }
    }

    /** The lever for the motors, of Create Aeronautics or of Create. */
    private static void lever(DeskBlockEntity be, Placed p, BlockState s, float pt, PoseStack ms, MultiBufferSource buffer, int light) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        float t = be.motorControl.lever() / 100.0F;
        ms.pushPose();
        ms.scale(LEVER, LEVER, LEVER);
        ms.translate(-0.5, 0.0, -0.5);
        CachedBuffers.partial(ETPartials.DESK.get(p.kind), s).<SuperByteBuffer>light(light).renderInto(ms, vc);
        CachedBuffers.partial(ETPartials.LEVER_LAMP, s)
            .<SuperByteBuffer>light(light)
            .<SuperByteBuffer>color((int)Mth.lerp(t, 44.0F, 205.0F) << 16 | (int)Mth.lerp(t, 3.0F, 0.0F) << 8)
            .renderInto(ms, vc);
        ms.popPose();
        move(ms, p.kind, be.motion(p, pt));
        ms.scale(LEVER, LEVER, LEVER);
        if (EnginesTransmission.AERONAUTICS) {
            ms.translate(-0.5, -0.1875, -0.5);
        } else {
            // Create's handle leans as at 0, ours is given upright.
            ms.mulPose(Axis.XP.rotationDegrees(45.0F));
            ms.translate(-0.5, -0.0625, -0.5);
        }

        CachedBuffers.partial(ETPartials.DESK_MOVING.get(p.kind), s).<SuperByteBuffer>light(light).renderInto(ms, vc);
        if (ETPartials.LEVER_BUTTON != null) {
            CachedBuffers.partial(ETPartials.LEVER_BUTTON, s).<SuperByteBuffer>light(light).renderInto(ms, vc);
        }
    }

    private static void instrument(DeskBlockEntity be, Placed p, BlockState s, float pt, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        switch (p.kind) {
            case AMMETER:
                gauge(p, Mth.lerp(pt, be.prevAmps, be.shownAmps), be.ampScale(), "amps", s, ms, buffer, light);
                return;
            case VOLTMETER:
                gauge(p, Mth.lerp(pt, be.prevVolts, be.shownVolts), be.voltScale(), "volts", s, ms, buffer, light);
                return;
            case SPEEDOMETER:
                gauge(p, be.kmh(pt) / DeskBlockEntity.KMH_SCALE, DeskBlockEntity.KMH_SCALE, "kmh", s, ms, buffer, light);
                return;
            case MOTOR_CONTROLLER:
                lever(be, p, s, pt, ms, buffer, light);
                return;
            default:
        }

        ms.pushPose();
        model(ms, p.kind);
        CachedBuffers.partial(ETPartials.DESK.get(p.kind), s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();
        switch (p.kind) {
            case TACHOMETER:
                numbers(ms, buffer, light, DeskBlockEntity.RPM_SCALE, 4, "rpm", DARK);
                needle(ms, buffer, light, overlay, Mth.lerp(pt, be.prevRpm, be.shownRpm) / DeskBlockEntity.RPM_SCALE);
                break;
            case PARKING_BRAKE:
                if (near(ms)) {
                    text("P", 0.0, 0.42, -1.45, 0.14, DARK, ms, buffer, light);
                }

                ms.pushPose();
                model(ms, p.kind);
                CachedBuffers.partial(ETPartials.BRAKE_LAMP, s)
                    .<SuperByteBuffer>light(be.parked() ? LightTexture.FULL_BRIGHT : light)
                    .<SuperByteBuffer>color(be.parked() ? 0xFF3322 : 0x571512)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
                ms.popPose();
                break;
            default:
        }

        if (!p.label().isEmpty()) {
            label(p, ms, buffer, light);
        }

        PartialModel moving = ETPartials.DESK_MOVING.get(p.kind);
        DeskGeometry.Motion m = be.motion(p, pt);
        if (moving != null && !m.hidden()) {
            move(ms, p.kind, m);
            model(ms, p.kind);
            CachedBuffers.partial(moving, s).<SuperByteBuffer>light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
    }

    private static void label(Placed p, PoseStack ms, MultiBufferSource buffer, int light) {
        double[] plate = p.kind.fixedBoxes()[p.kind.fixedBoxes().length - 1];
        int w = Minecraft.getInstance().font.width(p.label());
        double size = Math.min(0.095, (plate[3] - plate[0] - 0.2) / w);
        text(p.label(), (plate[0] + plate[3]) / 2.0, plate[4] + 0.02, (plate[2] + plate[5]) / 2.0, size, DARK, ms, buffer, light);
    }

    /** Writes on an instrument, readable for the driver; the place is in pixels from its middle, size: pixels per pixel of the font. */
    private static void text(String s, double u, double h, double v, double size, int colour, PoseStack ms, MultiBufferSource buffer, int light) {
        Font font = Minecraft.getInstance().font;
        float k = (float)(size / 16.0);
        ms.pushPose();
        ms.translate(u / 16.0, h / 16.0, v / 16.0);
        ms.mulPose(Axis.XP.rotationDegrees(90.0F));
        ms.mulPose(Axis.ZP.rotationDegrees(180.0F));
        ms.scale(k, k, k);
        font.drawInBatch(s, -font.width(s) / 2.0F, -3.5F, colour, false, ms.last().pose(), buffer, DisplayMode.POLYGON_OFFSET, 0, light);
        ms.popPose();
    }

    private static boolean near(PoseStack ms) {
        return within(ms, NUMBERS_SEEN);
    }

    private static boolean within(PoseStack ms, float blocks) {
        return ms.last().pose().getTranslation(new Vector3f()).lengthSquared() < blocks * blocks;
    }

    /** The needle's angle at this part of the scale: from the lower left round over the top to the lower right. */
    private static double angle(float f) {
        return Math.toRadians(-135.0F + 270.0F * f);
    }

    /** The numbers round a gauge, from 0 to the most, and what they are. */
    private static void numbers(PoseStack ms, MultiBufferSource buffer, int light, float most, int steps, String unit, int colour) {
        if (near(ms)) {
            for (int i = 0; i <= steps; i++) {
                double a = angle((float)i / steps);
                String n = Integer.toString(Math.round(most * i / steps));
                text(n, -Math.sin(a) * NUMBERS, 0.72, Math.cos(a) * NUMBERS, n.length() > 3 ? 0.045 : 0.055, colour, ms, buffer, light);
            }

            // Under the first and the last number, or it runs into them.
            text(I18n.get("create_engines_transmission.desk.gauge." + unit), 0.0, 0.72, -1.68, 0.045, colour, ms, buffer, light);
        }
    }

    private static void needle(PoseStack ms, MultiBufferSource buffer, int light, int overlay, float f) {
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        TextureAtlasSprite sp = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(RED);
        double a = angle(Mth.clamp(f, 0.0F, 1.05F));
        double dx = -Math.sin(a);
        double dz = Math.cos(a);
        double px = -dz;
        double pz = dx;
        double len = 0.10625;
        double w = 0.01125;
        double back = 0.025;
        double y = 0.046875;
        double[][] q = new double[][]{
            {-dx * back + px * w, -dz * back + pz * w},
            {dx * len + px * w * 0.4, dz * len + pz * w * 0.4},
            {dx * len - px * w * 0.4, dz * len - pz * w * 0.4},
            {-dx * back - px * w, -dz * back - pz * w}
        };
        Pose pose = ms.last();
        float u0 = sp.getU0();
        float u1 = sp.getU1();
        float v0 = sp.getV0();
        float v1 = sp.getV1();
        float[][] uv = new float[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};

        for (int side = 0; side < 2; side++) {
            for (int k = 0; k < 4; k++) {
                int i = side == 0 ? k : 3 - k;
                vc.addVertex(pose, (float)q[i][0], (float)y, (float)q[i][1])
                    .setColor(255, 255, 255, 255)
                    .setUv(uv[i][0], uv[i][1])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
        }
    }

    @Nullable
    private static DeskBlock.Instrument held() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !player.isSpectator()) {
            for (InteractionHand h : InteractionHand.values()) {
                DeskBlock.Instrument i = DeskBlock.Instrument.of(player.getItemInHand(h));
                if (i != null) {
                    return i;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    private static void preview(DeskBlockEntity be, PoseStack ms, MultiBufferSource buffer) {
        if (!Minecraft.getInstance().options.hideGui) {
            if (Minecraft.getInstance().hitResult instanceof BlockHitResult h && h.getType() == Type.BLOCK && h.getBlockPos().equals(be.getBlockPos())) {
                DeskBlock.Spot spot = DeskBlock.spot(be, h.getLocation());
                DeskBlock.Instrument put = held();
                boolean byPixels = put != null && PixelSnap.on(Minecraft.getInstance().player);
                DeskGeometry.Aim at = spot == null ? null : (put == null ? spot.aim() : be.placeAt(put, spot.aim(), byPixels));
                if (at != null && put != null) {
                    if (byPixels && at.surface() == put.surface) {
                        grid(put.surface, ms, buffer);
                    }
                    boolean free = be.placeProblem(put, at) == null;
                    boxes(put, at.u(), at.v(), DeskGeometry.Motion.REST, free ? 0.2F : 1.0F, free ? 1.0F : 0.15F, free ? 0.3F : 0.1F, 0.35F, 0.9F, ms, buffer);
                } else {
                    if (at != null && at.item() != null) {
                        ms.pushPose();
                        ms.translate(be.row().indexOf(spot.desk()) - be.row().indexOf(be), 0.0, 0.0);
                        boxes(at.item().kind, at.item().u, at.item().v, spot.desk().motion(at.item(), 1.0F), 0.0F, 0.0F, 0.0F, 0.0F, 0.55F, ms, buffer);
                        ms.popPose();
                    } else {
                        // One outline round the whole row.
                        int right = be.row().indexOf(be);
                        int left = be.row().size() - 1 - right;

                        for (double[] x : DeskGeometry.OUTLINE) {
                            x = x.clone();
                            x[0] -= 16.0 * right;
                            x[3] += 16.0 * left;
                            box(buffer.getBuffer(RenderType.lines()), ms, x, true, 0.0F, 0.0F, 0.0F, 0.4F);
                        }
                    }
                }
            }
        }
    }

    /** Whole pixels of the panel or of the front, drawn while Ctrl is held. */
    private static void grid(DeskGeometry.Surface f, PoseStack ms, MultiBufferSource buffer) {
        VertexConsumer vc = buffer.getBuffer(RenderType.lines());
        ms.pushPose();
        onto(ms, f, 0.0, 0.0);
        Pose pose = ms.last();
        float v0 = (float)f.bounds.v1();
        float v1 = (float)f.bounds.v2();

        for (int u = 0; u <= 16; u++) {
            line(vc, pose, u, v0, u, v1, u % 8 == 0 ? 0.55F : 0.22F);
        }

        for (int v = (int)Math.ceil(v0); v <= v1; v++) {
            line(vc, pose, 0.0F, v, 16.0F, v, v % 8 == 0 ? 0.55F : 0.22F);
        }

        ms.popPose();
    }

    private static void line(VertexConsumer vc, Pose pose, float u0, float v0, float u1, float v1, float a) {
        float nx = u1 > u0 ? 1.0F : 0.0F;
        vc.addVertex(pose, u0 / 16.0F, 0.004F, v0 / 16.0F).setColor(1.0F, 1.0F, 1.0F, a).setNormal(pose, nx, 0.0F, 1.0F - nx);
        vc.addVertex(pose, u1 / 16.0F, 0.004F, v1 / 16.0F).setColor(1.0F, 1.0F, 1.0F, a).setNormal(pose, nx, 0.0F, 1.0F - nx);
    }

    private static void boxes(        DeskBlock.Instrument kind,
        double u,
        double v,
        DeskGeometry.Motion m,
        float r,
        float g,
        float b,
        float fill,
        float line,
        PoseStack ms,
        MultiBufferSource buffer
    ) {
        ms.pushPose();
        onto(ms, kind.surface, u, v);

        for (int pass = fill > 0.0F ? 0 : 1; pass < 2; pass++) {
            VertexConsumer vc = buffer.getBuffer(pass == 0 ? RenderType.debugQuads() : RenderType.lines());

            for (double[] x : kind.fixedBoxes()) {
                box(vc, ms, x, pass == 1, r, g, b, pass == 0 ? fill : line);
            }

            if (kind.movingBoxes().length != 0 && !m.hidden()) {
                ms.pushPose();
                move(ms, kind, m);

                for (double[] x : kind.movingBoxes()) {
                    box(vc, ms, x, pass == 1, r, g, b, pass == 0 ? fill : line);
                }

                ms.popPose();
            }
        }

        ms.popPose();
    }

    private static void box(VertexConsumer vc, PoseStack ms, double[] x, boolean edges, float r, float g, float b, float a) {
        ms.pushPose();
        if (x.length > 6) {
            ms.translate(x[8] / 16.0, x[9] / 16.0, x[10] / 16.0);
            ms.mulPose((x[6] == 0.0 ? Axis.XP : (x[6] == 1.0 ? Axis.YP : Axis.ZP)).rotationDegrees((float)x[7]));
            ms.translate(-x[8] / 16.0, -x[9] / 16.0, -x[10] / 16.0);
        }

        Pose pose = ms.last();
        float grow = 0.03F;
        float[][] c = new float[8][];

        for (int i = 0; i < 8; i++) {
            c[i] = new float[]{
                (float)((i & 1) == 0 ? x[0] - grow : x[3] + grow) / 16.0F,
                (float)((i & 2) == 0 ? x[1] - grow : x[4] + grow) / 16.0F,
                (float)((i & 4) == 0 ? x[2] - grow : x[5] + grow) / 16.0F
            };
        }

        if (!edges) {
            for (int[] f : FACES) {
                for (int i : f) {
                    vc.addVertex(pose, c[i][0], c[i][1], c[i][2]).setColor(r, g, b, a);
                }
            }
        } else {
            for (int[] e : EDGES) {
                float nx = e[1] - e[0] == 1 ? 1.0F : 0.0F;
                float ny = e[1] - e[0] == 2 ? 1.0F : 0.0F;
                float nz = e[1] - e[0] == 4 ? 1.0F : 0.0F;

                for (int i : e) {
                    vc.addVertex(pose, c[i][0], c[i][1], c[i][2]).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
                }
            }
        }

        ms.popPose();
    }
}
