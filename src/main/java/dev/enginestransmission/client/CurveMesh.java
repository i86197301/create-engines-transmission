package dev.enginestransmission.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;

/** What a curve looks like: two contact wires in their holders, held apart by ties on a rod in the middle. Blocks, from its first cell. */
public final class CurveMesh {
    private static final double PIXEL = 0.0625;
    /** Blocks between two ties. */
    private static final double TIES = 1.4;
    private final List<CurveMesh.Face> faces = new ArrayList<>();
    private final double thick;

    private CurveMesh(double thick) {
        this.thick = thick * PIXEL;
    }

    /** left, right: the ways of both wires; thick: how much thicker than in the world, for small pictures of it. */
    public static List<CurveMesh.Face> of(List<Vec3> left, List<Vec3> right, double thick, double tieEvery) {
        CurveMesh m = new CurveMesh(thick);
        List<Vec3> mid = new ArrayList<>();

        for (int i = 0; i < left.size(); i++) {
            mid.add(left.get(i).lerp(right.get(i), 0.5));
        }

        for (List<Vec3> wire : List.of(left, right)) {
            m.along("copper", wire, 0.35, 7.6, 8.4);
            m.along("steel", wire, 0.55, 8.4, 9.3);
        }

        double length = 0.0;

        for (int i = 1; i < mid.size(); i++) {
            length += mid.get(i).distanceTo(mid.get(i - 1));
        }

        int ties = Math.max(2, (int)Math.round(length / tieEvery));
        double first = length / ties / 2.0;
        double over = 1.2 * m.thick;
        m.along("dark", part(mid, first - over, length - first + over), 0.45, 10.4, 11.2);

        for (int i = 0; i < ties; i++) {
            m.tie(mid, first + i * length / ties);
        }

        return m.faces;
    }

    public static List<CurveMesh.Face> of(List<Vec3> left, List<Vec3> right) {
        return of(left, right, 1.0, TIES);
    }

    private void tie(List<Vec3> mid, double at) {
        List<Vec3> here = part(mid, at - 0.01, at + 0.01);
        Vec3 ahead = here.getLast().subtract(here.getFirst()).normalize();
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
        Vec3 p = here.getFirst().lerp(here.getLast(), 0.5);

        for (int side = -1; side < 2; side += 2) {
            Vec3 w = p.add(right.scale(0.25 * side));
            this.block("cast", w, right, ahead, 0.95 * this.thick, 1.3 * this.thick, 8.7, 10.5);
            this.block("steel", w, right, ahead, 0.35 * this.thick, 0.4 * this.thick, 10.5, 11.2);
        }

        this.block("steel", p, right, ahead, 0.25, 0.45 * this.thick, 9.4, 10.2);
        this.block("yellow", p, right, ahead, 1.9 * PIXEL, 0.85 * this.thick, 9.1, 10.5);
        this.block("black", p, right, ahead, 0.7 * PIXEL, 0.95 * this.thick, 9.0, 10.6);
    }

    /** The piece of a way from one distance to another. */
    private static List<Vec3> part(List<Vec3> way, double from, double to) {
        List<Vec3> out = new ArrayList<>();
        double gone = 0.0;

        for (int i = 1; i < way.size(); i++) {
            Vec3 a = way.get(i - 1);
            Vec3 b = way.get(i);
            double length = a.distanceTo(b);
            if (out.isEmpty() && from < gone + length) {
                out.add(a.lerp(b, (from - gone) / length));
            }

            if (!out.isEmpty()) {
                if (to <= gone + length) {
                    out.add(a.lerp(b, (to - gone) / length));
                    return out;
                }

                out.add(b);
            }

            gone += length;
        }

        return out;
    }

    /** A bar along a way, so many pixels to either side; its pieces are cut to meet without gaps. */
    private void along(String look, List<Vec3> way, double half, double y0, double y1) {
        Vec3[][] rings = new Vec3[way.size()][];

        for (int i = 0; i < rings.length; i++) {
            Vec3 in = way.get(Math.max(i, 1)).subtract(way.get(Math.max(i, 1) - 1)).normalize();
            Vec3 on = way.get(Math.min(i + 1, rings.length - 1)).subtract(way.get(Math.min(i, rings.length - 2))).normalize();
            Vec3 ahead = in.add(on).normalize();
            Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x).scale(half * this.thick / ahead.dot(on));
            Vec3 p = way.get(i);
            Vec3 a = p.subtract(side);
            Vec3 b = p.add(side);
            rings[i] = new Vec3[]{a.with(Axis.Y, y0 * PIXEL), b.with(Axis.Y, y0 * PIXEL), b.with(Axis.Y, y1 * PIXEL), a.with(Axis.Y, y1 * PIXEL)};
        }

        for (int i = 1; i < rings.length; i++) {
            for (int k = 0; k < 4; k++) {
                this.face(look, rings[i - 1][k], rings[i - 1][(k + 1) % 4], rings[i][(k + 1) % 4], rings[i][k]);
            }
        }

        Vec3[] end = rings[rings.length - 1];
        this.face(look, rings[0][3], rings[0][2], rings[0][1], rings[0][0]);
        this.face(look, end[0], end[1], end[2], end[3]);
    }

    private void block(String look, Vec3 p, Vec3 right, Vec3 ahead, double w, double l, double y0, double y1) {
        Vec3[] v = new Vec3[8];

        for (int i = 0; i < 8; i++) {
            v[i] = p.add(right.scale((i & 1) == 0 ? -w : w)).add(ahead.scale((i & 2) == 0 ? -l : l)).with(Axis.Y, (i < 4 ? y0 : y1) * PIXEL);
        }

        this.face(look, v[0], v[1], v[3], v[2]);
        this.face(look, v[6], v[7], v[5], v[4]);
        this.face(look, v[4], v[5], v[1], v[0]);
        this.face(look, v[2], v[3], v[7], v[6]);
        this.face(look, v[2], v[6], v[4], v[0]);
        this.face(look, v[1], v[5], v[7], v[3]);
    }

    /** Corners go round counterclockwise when looked at from outside. */
    private void face(String look, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        this.faces.add(new CurveMesh.Face(look, List.of(a, b, c, d), Math.min(1.0, a.distanceTo(b)), Math.min(1.0, b.distanceTo(c))));
    }

    /** A flat face with four corners; w, h: how much of the texture goes on it. */
    public record Face(String look, List<Vec3> corners, double w, double h) {
    }
}
