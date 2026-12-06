package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimePuddle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class SlimePuddleRenderer extends EntityRenderer<SlimePuddle> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("tinkersnewlife", "textures/entity/slime_puddle_pixel.png");

    public SlimePuddleRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(SlimePuddle entity) { return TEXTURE; }

    @Override public void render(SlimePuddle puddle, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float age = (puddle.tickCount + partial) / SlimePuddle.LIFETIME;
        float size = .31F + .19F * Math.min(1, age * 5);
        int alpha = (int) (210 * Mth.clamp(puddle.attached() ? 1 - age : (1 - age) * 4, 0, 1));
        pose.pushPose();
        if (puddle.attached()) {
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        var vertices = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        var transform = pose.last();
        for (int i = 0; i < 4; i++) {
            int u = i == 1 || i == 2 ? 1 : 0;
            int v = i >= 2 ? 1 : 0;
            vertices.vertex(transform.pose(), u == 0 ? -size : size, 0, v == 0 ? size : -size)
                    .color(255, 255, 255, alpha).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(transform.normal(), 0, 1, 0).endVertex();
        }
        pose.popPose();
    }
}
