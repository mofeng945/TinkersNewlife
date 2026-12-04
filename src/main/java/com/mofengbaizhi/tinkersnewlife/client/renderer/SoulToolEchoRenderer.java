package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SoulToolEcho;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Keeps the upper-right corner of the tool model pointed along the shot. */
public final class SoulToolEchoRenderer extends EntityRenderer<SoulToolEcho> {
    private final ItemRenderer items;
    public SoulToolEchoRenderer(EntityRendererProvider.Context context) { super(context); items = context.getItemRenderer(); }

    @Override public void render(SoulToolEcho entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        Vec3 motion = entity.getDeltaMovement();
        Vec3 dir = motion.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : motion.normalize();
        pose.pushPose();
        try {
            // After aligning local +Z to flight, turn the sprite diagonal onto +Z.
            // Roll about +Z before that adjustment so the leading corner stays on the flight axis.
            pose.mulPose(new Quaternionf().rotationTo(0, 0, 1, (float) dir.x, (float) dir.y, (float) dir.z)
                    .rotateZ(entity.spin(partial) * net.minecraft.util.Mth.DEG_TO_RAD)
                    .rotateY(-net.minecraft.util.Mth.HALF_PI)
                    .rotateZ(-net.minecraft.util.Mth.PI / 4));
            items.renderStatic(entity.appearance(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, entity.level(), entity.getId());
        } finally { pose.popPose(); }
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(SoulToolEcho entity) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
    }
    @Override public Vec3 getRenderOffset(SoulToolEcho entity, float partialTick) { return Vec3.ZERO; }
}
