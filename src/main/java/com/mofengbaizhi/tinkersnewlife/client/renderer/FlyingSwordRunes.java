package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Dense seal-script runes clipped to the opaque pixels of each actual blade material. */
final class FlyingSwordRunes {
    // Angular seal and talisman forms based on 山、川、令、天、雨、雷.
    // Four coordinates describe each engraved stroke, with the character's top at +Y.
    private static final double[][] GLYPHS = {
            {0, .66, -.03, -.53, -.43, .24, -.40, -.53, -.40, -.53, .39, -.53,
                    .39, -.53, .43, .24, -.23, -.16, -.20, -.49, .20, -.16, .19, -.49},
            {-.37, .62, -.32, .07, -.32, .07, -.44, -.57, .02, .63, -.02, -.54,
                    .35, .61, .34, -.58, .34, -.58, .43, -.47},
            {-.46, .23, -.02, .64, -.02, .64, .45, .24, -.24, .14, .25, .14,
                    -.25, -.05, .23, -.05, .23, -.05, .23, -.34, .23, -.34, -.02, -.61,
                    -.02, -.24, -.02, -.61, -.02, -.61, -.19, -.50},
            {-.37, .56, .38, .56, -.45, .24, .45, .24, .02, .55, -.02, -.04,
                    -.02, -.04, -.43, -.60, -.02, -.04, .43, -.59},
            {-.41, .59, .41, .59, -.42, .37, .42, .37, -.42, .37, -.42, -.56,
                    .42, .37, .42, -.56, 0, .35, -.02, -.61, -.28, .10, -.15, -.05,
                    .14, .10, .29, -.06, -.28, -.29, -.15, -.43, .14, -.29, .29, -.44},
            {-.40, .62, .40, .62, -.43, .40, .43, .40, -.43, .40, -.43, .12,
                    .43, .40, .43, .12, 0, .40, 0, .04, -.26, .24, -.15, .12,
                    .15, .24, .28, .12, -.35, -.08, .35, -.08, -.35, -.08, -.35, -.61,
                    .35, -.08, .35, -.61, -.35, -.61, .35, -.61, -.34, -.34, .34, -.34,
                    0, -.09, 0, -.60}
    };
    private static final Map<BakedModel, List<Stroke>> STROKES = new IdentityHashMap<>();
    private record Stroke(Vec3 from, Vec3 to, Vec3 normal, double phase) {}
    private record Face(Vec3 origin, Vec3 horizontal, Vec3 vertical, double u, double v, Vec3 normal) {
        Vec3 point(double x, double y, int width, int height) {
            return origin.add(horizontal.scale(x / width - u)).add(vertical.scale(y / height - v))
                    .add(normal.scale(.045 / 16));
        }
    }

    private FlyingSwordRunes() {}

    static void clearModels() { STROKES.clear(); }

    static void render(BakedModel model, Matrix4f matrix, MultiBufferSource buffers, double time) {
        var vertices = buffers.getBuffer(DragonStaffSouls.LIGHT);
        double cycle = time / 96;
        for (var stroke : strokes(model)) {
            double wave = .5 + .5 * Math.cos(Math.PI * 2 * (cycle - stroke.phase()));
            double glow = wave * wave;
            int alpha = (int) (10 + 210 * glow);
            int color = 0xD6BB82;
            Vec3 width = stroke.to().subtract(stroke.from()).cross(stroke.normal()).normalize();
            strip(vertices, matrix, stroke, width.scale(.099 / 16), color, alpha / 4);
            strip(vertices, matrix, stroke, width.scale(.043 / 16), color, alpha);
            strip(vertices, matrix, stroke, width.scale(.018 / 16), 0xF5E5B0, (int) (110 * glow));
        }
    }

    private static List<Stroke> strokes(BakedModel model) {
        var cached = STROKES.get(model);
        if (cached != null) return cached;
        if (STROKES.size() >= 256) STROKES.clear();
        var result = new ArrayList<Stroke>();
        var random = RandomSource.create(42);
        for (int side = 0; side <= Direction.values().length; side++) {
            Direction face = side == Direction.values().length ? null : Direction.values()[side];
            random.setSeed(42);
            for (var quad : model.getQuads(null, face, random)) {
                if (quad.getDirection().getAxis() != Direction.Axis.Z
                        || !quad.getSprite().contents().name().getPath().contains("/blade")) continue;
                var surface = face(quad);
                if (surface != null) addRunes(result, surface, quad.getSprite());
            }
        }
        var immutable = List.copyOf(result);
        STROKES.put(model, immutable);
        return immutable;
    }

    private static Face face(BakedQuad quad) {
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        var sprite = quad.getSprite();
        double uSpan = sprite.getU1() - sprite.getU0();
        double vSpan = sprite.getV1() - sprite.getV0();
        double u = (Float.intBitsToFloat(data[4]) - sprite.getU0()) / uSpan;
        double v = (Float.intBitsToFloat(data[5]) - sprite.getV0()) / vSpan;
        double du1 = (Float.intBitsToFloat(data[stride + 4]) - Float.intBitsToFloat(data[4])) / uSpan;
        double dv1 = (Float.intBitsToFloat(data[stride + 5]) - Float.intBitsToFloat(data[5])) / vSpan;
        double du2 = (Float.intBitsToFloat(data[3 * stride + 4]) - Float.intBitsToFloat(data[4])) / uSpan;
        double dv2 = (Float.intBitsToFloat(data[3 * stride + 5]) - Float.intBitsToFloat(data[5])) / vSpan;
        double determinant = du1 * dv2 - du2 * dv1;
        if (Math.abs(determinant) < 1e-8) return null;
        Vec3 origin = position(data, 0);
        Vec3 first = position(data, stride).subtract(origin);
        Vec3 second = position(data, 3 * stride).subtract(origin);
        Vec3 horizontal = first.scale(dv2).subtract(second.scale(dv1)).scale(1 / determinant);
        Vec3 vertical = second.scale(du1).subtract(first.scale(du2)).scale(1 / determinant);
        Direction direction = quad.getDirection();
        return new Face(origin, horizontal, vertical, u, v,
                new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ()));
    }

    private static Vec3 position(int[] data, int offset) {
        return new Vec3(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]),
                Float.intBitsToFloat(data[offset + 2]));
    }

    private static void addRunes(List<Stroke> result, Face face, TextureAtlasSprite sprite) {
        int width = sprite.contents().width(), height = sprite.contents().height();
        var opaque = new ArrayList<int[]>();
        int minimum = Integer.MAX_VALUE, maximum = Integer.MIN_VALUE;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((sprite.getPixelRGBA(0, x, y) >>> 24) < 128) continue;
                opaque.add(new int[]{x, y});
                minimum = Math.min(minimum, x - y);
                maximum = Math.max(maximum, x - y);
            }
        }
        if (opaque.isEmpty() || maximum <= minimum) return;
        int runeCount = Mth.clamp((int) Math.ceil((maximum - minimum) / 3.0), 3, 12);
        double scale = (maximum - minimum) / (runeCount * Math.sqrt(2)) * .66;
        for (int rune = 0; rune < runeCount; rune++) {
            double phase = (rune + .5) / runeCount;
            double station = minimum + (maximum - minimum) * phase;
            double x = 0, y = 0;
            int count = 0;
            for (var pixel : opaque) {
                if (Math.abs(pixel[0] - pixel[1] - station) > 1) continue;
                x += pixel[0] + .5;
                y += pixel[1] + .5;
                count++;
            }
            if (count == 0) continue;
            x /= count;
            y /= count;
            double[] glyph = GLYPHS[rune % GLYPHS.length];
            for (int stroke = 0; stroke < glyph.length; stroke += 4) {
                double x0 = x + (glyph[stroke] + glyph[stroke + 1]) * scale / Math.sqrt(2);
                double y0 = y + (glyph[stroke] - glyph[stroke + 1]) * scale / Math.sqrt(2);
                double x1 = x + (glyph[stroke + 2] + glyph[stroke + 3]) * scale / Math.sqrt(2);
                double y1 = y + (glyph[stroke + 2] - glyph[stroke + 3]) * scale / Math.sqrt(2);
                int steps = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 4));
                for (int step = 0; step < steps; step++) {
                    double a = step / (double) steps, b = (step + 1.0) / steps;
                    double ax = Mth.lerp(a, x0, x1), ay = Mth.lerp(a, y0, y1);
                    double bx = Mth.lerp(b, x0, x1), by = Mth.lerp(b, y0, y1);
                    if (!opaque(sprite, ax, ay) || !opaque(sprite, bx, by)
                            || !opaque(sprite, (ax + bx) / 2, (ay + by) / 2)) continue;
                    result.add(new Stroke(face.point(ax, ay, width, height), face.point(bx, by, width, height),
                            face.normal(), phase));
                }
            }
        }
    }

    private static boolean opaque(TextureAtlasSprite sprite, double x, double y) {
        int pixelX = (int) Math.floor(x), pixelY = (int) Math.floor(y);
        return pixelX >= 0 && pixelY >= 0 && pixelX < sprite.contents().width() && pixelY < sprite.contents().height()
                && (sprite.getPixelRGBA(0, pixelX, pixelY) >>> 24) >= 128;
    }

    private static void strip(VertexConsumer vertices, Matrix4f matrix, Stroke stroke, Vec3 width, int color, int alpha) {
        vertex(vertices, matrix, stroke.from().subtract(width), color, alpha);
        vertex(vertices, matrix, stroke.to().subtract(width), color, alpha);
        vertex(vertices, matrix, stroke.to().add(width), color, alpha);
        vertex(vertices, matrix, stroke.from().add(width), color, alpha);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 point, int color, int alpha) {
        vertices.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }
}
