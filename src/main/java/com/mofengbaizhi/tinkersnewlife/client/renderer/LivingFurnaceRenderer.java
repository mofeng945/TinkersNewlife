package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;

public final class LivingFurnaceRenderer extends EntityRenderer<LivingFurnace> {
    public LivingFurnaceRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .42F;
    }

    @Override public void render(LivingFurnace furnace, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        double now = furnace.level().getGameTime() + partial;
        long start = furnace.isDeparting() ? furnace.departure() : furnace.arrival();
        float transition = start < 0 ? 1F
                : Mth.clamp((float) (now - start) / LivingFurnace.TRANSITION_TICKS, 0F, 1F);
        if (transition < 1F) drawSummoningCircle(pose, buffers, now, transition, furnace.isDeparting());

        float emerge = transition * transition * (3F - 2F * transition);
        float visible = furnace.isDeparting() ? 1F - emerge : emerge;
        float shakeAge = furnace.refusal() < 0 ? 16F : (float) (now - furnace.refusal());
        float shake = shakeAge >= 0F && shakeAge < 16F
                ? Mth.sin(shakeAge * 1.25F) * 13F * (1F - shakeAge / 16F) : 0F;
        pose.pushPose();
        try {
            pose.translate(0, (visible - 1F) * .94F - (furnace.isSitting() ? .11F : 0), 0);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(0, .4, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(shake));
            pose.translate(-.5, -.4, -.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    TinkerSmeltery.searedMelter.get().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        } finally {
            pose.popPose();
        }
        if (transition >= 1F) super.render(furnace, yaw, partial, pose, buffers, light);
    }

    private static void drawSummoningCircle(PoseStack pose, MultiBufferSource buffers, double time,
                                            float progress, boolean departing) {
        float edge = Mth.clamp(Math.min(progress * 9F, (1F - progress) * 6F), 0F, 1F);
        float radius = .82F + (departing ? -progress : progress) * .12F;
        float alpha = .95F * edge;
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        var transform = pose.last();
        double angle = time * (departing ? -.12 : .12);
        for (int i = 0; i < 36; i++) {
            line(lines, transform, angle + i * Math.PI / 18, angle + (i + 1) * Math.PI / 18, radius, alpha);
        }
        for (int triangle = 0; triangle < 2; triangle++) {
            double offset = angle + triangle * Math.PI / 3;
            for (int i = 0; i < 3; i++) {
                line(lines, transform, offset + i * 2 * Math.PI / 3, offset + (i + 1) * 2 * Math.PI / 3,
                        radius * .93F, alpha);
            }
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose transform, double from, double to,
                             float radius, float alpha) {
        float x1 = (float) Math.cos(from) * radius;
        float z1 = (float) Math.sin(from) * radius;
        float x2 = (float) Math.cos(to) * radius;
        float z2 = (float) Math.sin(to) * radius;
        float length = Mth.sqrt((x2 - x1) * (x2 - x1) + (z2 - z1) * (z2 - z1));
        float nx = (x2 - x1) / length;
        float nz = (z2 - z1) / length;
        lines.vertex(transform.pose(), x1, .035F, z1).color(1F, .62F, .30F, alpha)
                .normal(transform.normal(), nx, 0F, nz).endVertex();
        lines.vertex(transform.pose(), x2, .035F, z2).color(1F, .62F, .30F, alpha)
                .normal(transform.normal(), nx, 0F, nz).endVertex();
    }

    @Override public ResourceLocation getTextureLocation(LivingFurnace furnace) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
