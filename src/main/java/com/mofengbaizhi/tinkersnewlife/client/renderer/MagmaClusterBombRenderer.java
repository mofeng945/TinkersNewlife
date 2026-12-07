package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.MagmaClusterBomb;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.LavaSlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class MagmaClusterBombRenderer extends EntityRenderer<MagmaClusterBomb> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/entity/slime/magmacube.png");
    private final LavaSlimeModel<?> cube;

    public MagmaClusterBombRenderer(EntityRendererProvider.Context context) {
        super(context);
        cube = new LavaSlimeModel<>(context.bakeLayer(ModelLayers.MAGMA_CUBE));
    }

    @Override public ResourceLocation getTextureLocation(MagmaClusterBomb bomb) { return TEXTURE; }

    @Override public void render(MagmaClusterBomb bomb, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float scale = bomb.isChild() ? .48F : .95F;
        pose.pushPose();
        pose.translate(0, scale * 1.35, 0);
        pose.scale(-scale, -scale, scale);
        cube.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        pose.popPose();
        super.render(bomb, yaw, partial, pose, buffers, light);
    }
}
