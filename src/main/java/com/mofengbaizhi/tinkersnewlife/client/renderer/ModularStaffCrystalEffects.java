package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

final class ModularStaffCrystalEffects {
    private static final float CENTER_Y = 55.8F;
    private static final int BURSTS_PER_LOOP = 6;

    private ModularStaffCrystalEffects() {}

    static void render(PoseStack.Pose pose, MultiBufferSource buffers, ResourceLocation atlas, float phase, int overlay) {
        float clock = phase * BURSTS_PER_LOOP;
        int burst = (int) clock;
        float age = (clock - burst) / .34F;
        if (age >= 1) return;
        float fade = Math.min(1F, age * 12F) * (1F - age);
        if (fade <= 0) return;

        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(atlas));
        float side = (burst & 1) == 0 ? 1F : -1F;
        float y = CENTER_Y + (burst % 3 - 1) * 1.15F;
        float z = burst % 2 == 0 ? -.64F : .64F;
        float x = side * .79F;

        // A short zigzag rides beside the rotating spindle.
        stroke(glow, pose, x, y - 1.55F, x + side * .25F, y - .57F, z, .055F, fade, overlay);
        stroke(glow, pose, x + side * .25F, y - .57F, x - side * .14F, y + .12F, z, .055F, fade, overlay);
        stroke(glow, pose, x - side * .14F, y + .12F, x + side * .18F, y + .76F, z, .044F, fade, overlay);
        stroke(glow, pose, x + side * .18F, y + .76F, x - side * .08F, y + 1.38F, z, .034F, fade, overlay);

        // A brief glint and three sparks share the same pulse, then drift away.
        stroke(glow, pose, x - .30F, y, x + .30F, y, z, .065F, fade, overlay);
        stroke(glow, pose, x, y - .41F, x, y + .41F, z, .052F, fade, overlay);
        for (int i = 0; i < 3; i++) {
            float dx = side * (.48F + .16F * i) * age;
            float dy = (i - 1) * (.31F + .75F * age);
            float sparkX = x + dx;
            float sparkY = y + dy;
            stroke(glow, pose, sparkX, sparkY, sparkX + side * .16F, sparkY + (i - 1) * .12F,
                    z, .035F, fade * .85F, overlay);
        }
    }

    private static void stroke(VertexConsumer out, PoseStack.Pose pose, float ax, float ay, float bx, float by,
                               float z, float width, float alpha, int overlay) {
        float length = (float) Math.hypot(bx - ax, by - ay);
        float dx = (ay - by) * width / length;
        float dy = (bx - ax) * width / length;
        // A wide violet fringe and a narrower white center read at hand scale.
        quad(out, pose, ax, ay, bx, by, z, dx * 2.2F, dy * 2.2F, .64F, .40F, 1F, alpha * .28F, overlay);
        quad(out, pose, ax, ay, bx, by, z, dx, dy, .96F, .89F, 1F, alpha, overlay);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, float ax, float ay, float bx, float by,
                             float z, float dx, float dy, float r, float g, float b, float alpha, int overlay) {
        vertex(out, pose, ax + dx, ay + dy, z, r, g, b, alpha, overlay);
        vertex(out, pose, ax - dx, ay - dy, z, r, g, b, alpha, overlay);
        vertex(out, pose, bx - dx, by - dy, z, r, g, b, alpha, overlay);
        vertex(out, pose, bx + dx, by + dy, z, r, g, b, alpha, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               float r, float g, float b, float alpha, int overlay) {
        // Center of the solid white swatch in the gray staff atlas.
        out.vertex(pose.pose(), x, y, z).color(r, g, b, alpha).uv(4F / 96F, .5F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 0, 1).endVertex();
    }
}
