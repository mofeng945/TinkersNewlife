package com.mofengbaizhi.starall_lib.api.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Emit a double-sided portal into the caller's position/color quad buffer. Angles are radians. */
public record PortalRenderer(int highlight, int rimColor, int fillColor, int starCount) {
    public void draw(VertexConsumer quads, Matrix4f matrix, Vec3 center, float width, float height,
                             double age, double yaw, boolean fill, boolean stars) {
        for (int i = 0; i < 16; i++) {
            Vec3 a = rim(center, width, height, age, i, yaw);
            Vec3 b = rim(center, width, height, age, i + 1, yaw);
            Vec3 innerA = a.lerp(center, .12);
            Vec3 innerB = b.lerp(center, .12);
            quad(quads, matrix, a, b, innerB, innerA, i % 3 == 0 ? highlight : rimColor);
            if (fill) {
                int violet = 17 + (int) (10 * (1 + Math.sin(i * .61 + age * .065)));
                quad(quads, matrix, innerA, innerB, center, center, fillColor | violet);
            }
        }
        if (stars) stars(quads, matrix, center, width, height, age, fill);
    }

    private void stars(VertexConsumer quads, Matrix4f matrix, Vec3 center, float width,
                              float height, double age, boolean filled) {
        // Fixed angular spacing keeps the starfield coherent as the aperture opens.
        for (int i = 0; i < starCount; i++) {
            double angle = i * 2.399963 + age * .013;
            double radius = .74 * Math.sqrt((i + .5) / starCount);
            double size = (i % 9 == 0 ? .025 : .012) * width;
            Vec3 p = center.add(Math.cos(angle) * radius * width, Math.sin(angle) * radius * height,
                    filled ? .009 : 0);
            int light = 135 + (int) (56 * (1 + Math.sin(i * 1.7 + age * .19)));
            int color = 0xFF000000 | light << 16 | light << 8 | 255;
            quad(quads, matrix, p.add(0, size * 1.5, 0), p.add(size, 0, 0),
                    p.add(0, -size * 1.5, 0), p.add(-size, 0, 0), color);
        }
    }

    private static Vec3 rim(Vec3 center, float width, float height, double age, int index, double yaw) {
        double angle = index * Math.PI / 8;
        double jitter = 1 + .08 * Math.sin(angle * 7 - age * .55);
        double x = Math.cos(angle) * width * jitter;
        return center.add(Math.cos(yaw) * x, Math.sin(angle) * height * jitter, Math.sin(yaw) * x);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        vertex(out, matrix, a, color);
        vertex(out, matrix, b, color);
        vertex(out, matrix, c, color);
        vertex(out, matrix, d, color);
        vertex(out, matrix, d, color);
        vertex(out, matrix, c, color);
        vertex(out, matrix, b, color);
        vertex(out, matrix, a, color);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, int color) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).endVertex();
    }
}
