package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SoulToolEcho;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

public final class SoulToolEchoRenderer extends EntityRenderer<SoulToolEcho> {
    private final ItemRenderer items;
    public SoulToolEchoRenderer(EntityRendererProvider.Context context) { super(context); items = context.getItemRenderer(); }
    @Override public void render(SoulToolEcho entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        pose.pushPose();
        try {
            pose.translate(0, .025 * Math.sin((entity.tickCount + partial) * .24), 0);
            pose.mulPose(Axis.YP.rotationDegrees(entity.spin(partial)));
            pose.mulPose(Axis.XP.rotationDegrees(18));
            items.renderStatic(entity.appearance(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, entity.level(), entity.getId());
        } finally { pose.popPose(); }
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(SoulToolEcho entity) { return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS; }
    @Override public Vec3 getRenderOffset(SoulToolEcho entity, float partialTick) { return Vec3.ZERO; }
}
