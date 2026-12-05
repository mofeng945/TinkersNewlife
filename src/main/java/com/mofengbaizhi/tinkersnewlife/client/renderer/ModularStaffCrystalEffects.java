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
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucent(atlas));
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        for (int i = 0; i < 9; i++) {
            float clock = ticks / 13F + i / 9F;
            int cycle = (int) clock;
            float life = clock - cycle;
            double angle = i * 2.399963 + cycle * 1.83 + life * .85;
            float dx = (float) Math.cos(angle) * 9F;
            float dy = (i % 5 - 2) * 3.6F;
            float dz = (float) Math.sin(angle) * 9F;
            for (int trail = 2; trail >= 0; trail--) {
                float progress = Math.max(0F, life - trail * .065F);
                float distance = 1F - progress * progress;
                float alpha = Math.min(1F, progress * 13F) * (1F - trail * .29F);
                float size = (.70F - trail * .16F) * (1F - progress * .43F);
                float intensity = progress * progress;
                chargeMote(glow, pose, dx * distance, CENTER_Y + dy * distance, dz * distance,
                        size, alpha, intensity, overlay);
            }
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

    private static void chargeMote(VertexConsumer out, PoseStack.Pose pose, float x, float y,
                                   float z, float size, float alpha, float intensity, int overlay) {
        float halo = size * (1.7F + intensity * .65F);
        float haloAlpha = alpha * (.22F + intensity * .30F);
        vertex(out, pose, x, y - halo, z, .66F, .40F, 1F, haloAlpha, overlay);
        vertex(out, pose, x - halo, y, z, .66F, .40F, 1F, haloAlpha, overlay);
        vertex(out, pose, x, y + halo, z, .66F, .40F, 1F, haloAlpha, overlay);
        vertex(out, pose, x + halo, y, z, .66F, .40F, 1F, haloAlpha, overlay);
        float green = .82F + .18F * intensity;
        vertex(out, pose, x, y - size, z, 1F, green, 1F, alpha, overlay);
        vertex(out, pose, x - size, y, z, 1F, green, 1F, alpha, overlay);
        vertex(out, pose, x, y + size, z, 1F, 1F, 1F, alpha, overlay);
        vertex(out, pose, x + size, y, z, 1F, green, 1F, alpha, overlay);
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
