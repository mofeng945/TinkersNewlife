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

    static void renderCharging(PoseStack.Pose pose, MultiBufferSource buffers, ResourceLocation atlas, float ticks) {
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(atlas));
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        for (int i = 0; i < 8; i++) {
            float life = (ticks / 14F + i / 8F) % 1F;
            double angle = ticks * .28 + i * 2.399963;
            float radius = 3.0F - life * 1.0F;
            float x = (float) Math.cos(angle) * radius;
            float y = CENTER_Y + (i % 3 - 1) * (1F - life) * 3.2F;
            float z = (float) Math.sin(angle) * radius;
            float alpha = (float) Math.sin(life * Math.PI);
            float size = .24F + .22F * alpha;
            stroke(glow, pose, x - size, y, x + size, y, z, .065F, alpha, overlay);
            stroke(glow, pose, x, y - size, x, y + size, z, .065F, alpha, overlay);
            // A perpendicular facet keeps the mote visible when the first facet is edge-on.
            perpendicularMote(glow, pose, x, y, z, size, alpha * .6F, overlay);
        }
    }

    static void render(PoseStack.Pose pose, MultiBufferSource buffers, ResourceLocation atlas, float phase, int overlay) {
        float clock = phase * BURSTS_PER_LOOP;
        int burst = (int) clock;
        float age = clock - burst;
        float fade = (float) Math.sin(age * Math.PI);

        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(atlas));
        float side = (burst & 1) == 0 ? 1F : -1F;
        float y = CENTER_Y + (burst % 3 - 1) * 1.15F;
        float z = burst % 2 == 0 ? -1.75F : 1.75F;
        float x = side * 2.1F;

        // A short zigzag rides beside the rotating spindle.
        stroke(glow, pose, x, y - 1.55F, x + side * .25F, y - .57F, z, .055F, fade, overlay);
        stroke(glow, pose, x + side * .25F, y - .57F, x - side * .14F, y + .12F, z, .055F, fade, overlay);
        stroke(glow, pose, x - side * .14F, y + .12F, x + side * .18F, y + .76F, z, .044F, fade, overlay);
        stroke(glow, pose, x + side * .18F, y + .76F, x - side * .08F, y + 1.38F, z, .034F, fade, overlay);

        float pulse = fade * fade;
        stroke(glow, pose, x - .61F, y, x + .61F, y, z, .09F, pulse, overlay);
        stroke(glow, pose, x, y - .78F, x, y + .78F, z, .075F, pulse, overlay);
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
        float dx = (ay - by) * width * 2.3F / length;
        float dy = (bx - ax) * width * 2.3F / length;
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

    private static void perpendicularMote(VertexConsumer out, PoseStack.Pose pose, float x, float y,
                                          float z, float size, float alpha, int overlay) {
        vertex(out, pose, x, y - size, z, .78F, .54F, 1F, alpha, overlay);
        vertex(out, pose, x, y, z - size, .78F, .54F, 1F, alpha, overlay);
        vertex(out, pose, x, y + size, z, .78F, .54F, 1F, alpha, overlay);
        vertex(out, pose, x, y, z + size, .78F, .54F, 1F, alpha, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               float r, float g, float b, float alpha, int overlay) {
        // Center of the solid white swatch in the gray staff atlas.
        out.vertex(pose.pose(), x, y, z).color(r, g, b, alpha).uv(4F / 96F, .5F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 0, 1).endVertex();
    }
}
