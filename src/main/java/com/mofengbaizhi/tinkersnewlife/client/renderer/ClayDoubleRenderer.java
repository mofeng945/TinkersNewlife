package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.LavaSlimeModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;

public final class ClayDoubleRenderer extends HumanoidMobRenderer<ClayDouble, PlayerModel<ClayDouble>> {
    private static final ResourceLocation CLAY = new ResourceLocation("tinkersnewlife", "textures/entity/clay_double.png");
    private static final ResourceLocation TERRACUBE = new ResourceLocation("tconstruct", "textures/entity/terracube.png");
    private static final int CUBE_GROWTH_TICKS = 8;
    private final LavaSlimeModel<?> cube;
    private final PlayerModel<ClayDouble> wide;
    private final PlayerModel<ClayDouble> slim;

    public ClayDoubleRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context, false), .4F);
        cube = new LavaSlimeModel<>(context.bakeLayer(ModelLayers.MAGMA_CUBE));
        wide = model;
        slim = new Model(context, true);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        addLayer(new RenderLayer<ClayDouble, PlayerModel<ClayDouble>>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ClayDouble entity,
                                         float limb, float speed, float partial, float age, float yaw, float pitch) {
                if (entity.tickCount < ClayDouble.SHAPE_TICKS || entity.tickCount >= ClayDouble.MORPH_TICKS
                        || entity.isInvisible()) return;
                float alpha = skinProgress(entity.tickCount + partial);
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(ownerSkin(entity))),
                        light, LivingEntityRenderer.getOverlayCoords(entity, 0), 1, 1, 1, alpha);
            }
        });
    }

    @Override public void render(ClayDouble entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (entity.isInvisible()) {
            if (entity.departureTicks() == 0 && entity.tickCount >= ClayDouble.MORPH_TICKS) {
                super.render(entity, yaw, partial, pose, buffers, light);
            }
            return;
        }
        float age = entity.tickCount + partial;
        if (entity.departureTicks() > 0) {
            float exitAge = entity.departureTicks() - 1 + partial;
            float fall = Mth.clamp((exitAge - 1) / 9, 0, 1);
            float sink = ease((exitAge - 16) / 16);
            renderCube(pose, buffers, light, yaw, .95F, .7F * (1 - fall * fall) - .75F * sink, 1);
            return;
        }
        if (age < CUBE_GROWTH_TICKS) {
            renderCube(pose, buffers, light, yaw, Mth.lerp(ease(age / CUBE_GROWTH_TICKS), .1F, 1), 0, 1);
            return;
        }
        model = entity.owner() instanceof AbstractClientPlayer owner && owner.getModelName().equals("slim") ? slim : wide;
        float shape = shapeProgress(age);
        Model playerModel = (Model) model;
        playerModel.shapeAlpha = shape;
        try {
            super.render(entity, yaw, partial, pose, buffers, light);
        } finally {
            playerModel.shapeAlpha = 1;
        }
        float cubeAlpha = 1 - shape;
        if (cubeAlpha > 0) {
            renderCube(pose, buffers, light, yaw + spin(age), 1, 0, cubeAlpha);
        }
    }

    private void renderCube(PoseStack pose, MultiBufferSource buffers, int light, float yaw,
                            float scale, float elevation, float alpha) {
        pose.pushPose();
        pose.translate(0, elevation, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-scale, -scale, scale);
        pose.translate(0, -1.501, 0);
        var type = alpha < 1 ? RenderType.entityTranslucent(TERRACUBE) : RenderType.entityCutoutNoCull(TERRACUBE);
        cube.renderToBuffer(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY,
                1, 1, 1, alpha);
        pose.popPose();
    }

    @Override protected void scale(ClayDouble entity, PoseStack pose, float partial) {
        float age = entity.tickCount + partial;
        if (age >= ClayDouble.SHAPE_TICKS) return;
        float shape = shapeProgress(age);
        pose.mulPose(Axis.YP.rotationDegrees(-spin(age)));
        pose.scale(Mth.lerp(shape, .72F, 1), Mth.lerp(shape, .26F, 1), Mth.lerp(shape, .85F, 1));
    }

    private static float shapeProgress(float age) {
        return ease((age - CUBE_GROWTH_TICKS) / (ClayDouble.SHAPE_TICKS - CUBE_GROWTH_TICKS));
    }

    private static float spin(float age) {
        return 360 * shapeProgress(age);
    }

    private static float skinProgress(float age) {
        return ease((age - ClayDouble.SHAPE_TICKS) / (ClayDouble.MORPH_TICKS - ClayDouble.SHAPE_TICKS));
    }

    private static float ease(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override protected RenderType getRenderType(ClayDouble entity, boolean visible, boolean translucent, boolean glowing) {
        if (visible && entity.tickCount < ClayDouble.SHAPE_TICKS) return RenderType.entityTranslucent(CLAY);
        return super.getRenderType(entity, visible, translucent, glowing);
    }

    @Override public ResourceLocation getTextureLocation(ClayDouble entity) {
        return entity.tickCount < ClayDouble.MORPH_TICKS ? CLAY : ownerSkin(entity);
    }

    private static ResourceLocation ownerSkin(ClayDouble entity) {
        return entity.owner() instanceof AbstractClientPlayer owner ? owner.getSkinTextureLocation()
                : DefaultPlayerSkin.getDefaultSkin();
    }

    private static final class Model extends PlayerModel<ClayDouble> {
        private float shapeAlpha = 1;

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                             float red, float green, float blue, float alpha) {
            super.renderToBuffer(pose, vertices, light, overlay, red, green, blue, alpha * shapeAlpha);
        }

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
