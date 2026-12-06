package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.ArtificeSlime;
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
    private static final ResourceLocation EMBERS = TinkersNewlife.prefix("textures/entity/artifice_slime_embers.png");

    public ArtificeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), .25F);
        var shell = new SlimeModel<ArtificeSlime>(context.bakeLayer(ModelLayers.SLIME_OUTER));
        addLayer(new RenderLayer<ArtificeSlime, SlimeModel<ArtificeSlime>>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArtificeSlime slime,
                                         float limb, float speed, float partial, float age, float yaw, float pitch) {
                if (slime.isInvisible()) return;
                shell.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentCull(SHELL)),
                        light, LivingEntityRenderer.getOverlayCoords(slime, 0), 1, 1, 1, 1);
                shell.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EMBERS)),
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
        });
    }

    @Override protected void scale(ArtificeSlime slime, PoseStack pose, float partial) {
        float squish = Mth.lerp(partial, slime.oSquish, slime.squish) / 1.5F;
        float width = 1 / (1 + squish);
        pose.scale(width, 1 / width, width);
    }

    @Override public ResourceLocation getTextureLocation(ArtificeSlime entity) {
        return TEXTURE;
    }
}
