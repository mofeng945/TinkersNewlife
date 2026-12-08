package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.ArtificeSlime;
import com.mofengbaizhi.tinkersnewlife.content.entity.ArtificeSlimeCrystal;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ArtificeSlimeRenderer extends MobRenderer<ArtificeSlime, SlimeModel<ArtificeSlime>> {
    private static final ResourceLocation TEXTURE = TinkersNewlife.prefix("textures/entity/artifice_slime_brick.png");

    private static final ResourceLocation SHELL = TinkersNewlife.prefix("textures/entity/artifice_slime_clear_shell.png");
    private static final ResourceLocation PINK_BODY = TinkersNewlife.prefix("textures/entity/artifice_slime_pink_body.png");
    private static final ResourceLocation PINK_SHELL = TinkersNewlife.prefix("textures/entity/artifice_slime_pink_shell.png");
    private static final ResourceLocation EMBERS = TinkersNewlife.prefix("textures/entity/artifice_slime_embers.png");

    public ArtificeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), .25F);
        var shell = new SlimeModel<ArtificeSlime>(context.bakeLayer(ModelLayers.SLIME_OUTER));
        addLayer(new RenderLayer<ArtificeSlime, SlimeModel<ArtificeSlime>>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArtificeSlime slime,
                                         float limb, float speed, float partial, float age, float yaw, float pitch) {
                if (slime.isInvisible()) return;
                renderCrystals(pose, buffers, light, slime, partial);
                ResourceLocation shellTexture = slime.isPink() ? PINK_SHELL : SHELL;
                shell.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentCull(shellTexture)),
                        light, LivingEntityRenderer.getOverlayCoords(slime, 0), 1, 1, 1, 1);
                shell.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EMBERS)),
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    private static void renderCrystals(PoseStack pose, MultiBufferSource buffers, int light,
                                       ArtificeSlime slime, float partial) {
        var state = slime.digestion();
        if (state.isEmpty()) return;
        int[] crystals = state.getIntArray("Crystals");
        int[] remaining = state.getIntArray("Remaining");
        int[] anchors = state.getIntArray("Anchors");
        float elapsed = Math.max(0, slime.level().getGameTime() - state.getLong("Tick") + partial);
        var renderer = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < Math.min(crystals.length, remaining.length); i++) {
            float progress = Mth.clamp((remaining[i] - elapsed) / ArtificeSlime.DIGEST_TICKS, 0, 1);
            if (progress <= 0) continue;
            var stack = ArtificeSlimeCrystal.stack(crystals[i]);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            int index = i * 3;
            float x = index + 2 < anchors.length ? anchors[index] / 1000F : (i % 2 == 0 ? -.083F : .083F);
            float y = index + 2 < anchors.length ? anchors[index + 1] / 1000F : .06F;
            float z = index + 2 < anchors.length ? anchors[index + 2] / 1000F : -.25F;
            float inward = 1 - progress;
            // Travel through the shell, then retract into the opaque core at the end.
            float distance = Mth.lerp(inward, 1.02F, .84F) * Mth.clamp(progress * 100, 0, 1);
            float size = .34F * Mth.clamp(progress * 100, 0, 1);
            pose.translate(x * distance, 1.25F + y * distance, z * distance);
            if (Math.abs(y) >= Math.max(Math.abs(x), Math.abs(z))) {
                pose.mulPose(Axis.XP.rotationDegrees(y < 0 ? 90 : -90));
            } else {
                float yaw = Math.abs(x) > Math.abs(z) ? Math.copySign(90, x) : (z < 0 ? 180 : 0);
                pose.mulPose(Axis.YP.rotationDegrees(yaw));
            }
            pose.scale(size, size, size);
            renderer.renderStatic(stack, ItemDisplayContext.FIXED, light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, buffers, slime.level(), i);
            pose.popPose();
        }
    }

    @Override protected void scale(ArtificeSlime slime, PoseStack pose, float partial) {
        float squish = Mth.lerp(partial, slime.oSquish, slime.squish) / 1.5F;
        float width = 1 / (1 + squish);
        float stage = slime.stage();
        int swallow = slime.swallowAge();
        if (swallow >= 0) {
            float age = swallow + partial;
            float windup = ArtificeSlime.SWALLOW_WINDUP;
            float height = age <= windup ? Mth.lerp(age / windup, 1F, .20F)
                    : Mth.lerp(Mth.clamp((age - windup) / 4F, 0, 1), .20F, 1.12F);
            float dive = Mth.clamp((age - ArtificeSlime.SWALLOW_DIVE) / 3F, 0, 1);
            height = Mth.lerp(dive, height, .68F);
            float spread = 1F + (1F - height) * .28F;
            pose.scale(stage * spread, stage * height, stage * spread);
            return;
        }
        float shake = Math.max(0, slime.shakeTicks() - partial);
        if (shake > 0) pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(shake * 2.3F) * shake * .8F));
        pose.scale(width * stage, stage / width, width * stage);
    }

    @Override public ResourceLocation getTextureLocation(ArtificeSlime entity) {
        return entity.isPink() ? PINK_BODY : TEXTURE;
    }
}
