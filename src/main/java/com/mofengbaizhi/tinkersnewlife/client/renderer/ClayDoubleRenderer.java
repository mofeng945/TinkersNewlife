package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

public final class ClayDoubleRenderer extends HumanoidMobRenderer<ClayDouble, PlayerModel<ClayDouble>> {
    private static final ResourceLocation CLAY = new ResourceLocation("tinkersnewlife", "textures/entity/clay_double.png");
    private final PlayerModel<ClayDouble> wide;
    private final PlayerModel<ClayDouble> slim;

    public ClayDoubleRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context, false), .4F);
        wide = model;
        slim = new Model(context, true);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override public void render(ClayDouble entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model = entity.departureTicks() == 0 && entity.tickCount >= ClayDouble.MORPH_TICKS && entity.owner() instanceof AbstractClientPlayer owner
                && owner.getModelName().equals("slim") ? slim : wide;
        pose.pushPose();
        if (entity.departureTicks() > 0) {
            float age = entity.departureTicks() - 1 + partial;
            // Drop a compact clay creature, then sink it into the ground.
            float drop = Math.max(0, 1 - age / 10);
            float sink = Math.max(0, (age - 16) / 16);
            pose.translate(0, .7F * drop * drop - .85F * sink, 0);
            pose.scale(.55F, .55F, .55F);
        }
        super.render(entity, yaw, partial, pose, buffers, light);
        pose.popPose();
    }

    @Override protected void scale(ClayDouble entity, PoseStack pose, float partial) {
        if (entity.departureTicks() > 0) return;
        float progress = (entity.tickCount + partial) / ClayDouble.MORPH_TICKS;
        if (progress < 1) {
            pose.mulPose(Axis.YP.rotationDegrees(720 * progress));
            float growth = .1F + .9F * progress;
            pose.scale(growth * (1.15F - .15F * progress), growth * (.78F + .22F * progress),
                    growth * (1.15F - .15F * progress));
        }
    }

    @Override public ResourceLocation getTextureLocation(ClayDouble entity) {
        if (entity.departureTicks() > 0 || entity.tickCount < ClayDouble.MORPH_TICKS) return CLAY;
        return entity.owner() instanceof AbstractClientPlayer owner ? owner.getSkinTextureLocation()
                : DefaultPlayerSkin.getDefaultSkin();
    }

    private static final class Model extends PlayerModel<ClayDouble> {
        Model(EntityRendererProvider.Context context, boolean slim) {
            super(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        }
        @Override public void setupAnim(ClayDouble entity, float limb, float speed, float age, float yaw, float pitch) {
            super.setupAnim(entity, limb, speed, age, yaw, pitch);
            if (entity.gesture() == 0) return;
            float wave = (float) Math.sin(age * .9F) * .32F;
            rightArm.xRot = -1.55F + wave;
            leftArm.xRot = -1.55F - wave;
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }
}
