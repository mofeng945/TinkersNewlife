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

/** Tumbles the thrown weapon around its own flight axis rather than a fixed world axis. */
public final class SoulToolEchoRenderer extends EntityRenderer<SoulToolEcho> {
    private final ItemRenderer items;
    public SoulToolEchoRenderer(EntityRendererProvider.Context context) { super(context); items = context.getItemRenderer(); }

    @Override public void render(SoulToolEcho entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        Vec3 motion = entity.getDeltaMovement();
        Vec3 dir = motion.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : motion.normalize();
        pose.pushPose();
        try {
            // Map the model's local +Z onto the travel direction, then tumble about that local axis.
            pose.mulPose(new Quaternionf().rotationTo(0, 0, 1, (float) dir.x, (float) dir.y, (float) dir.z));
            pose.mulPose(new Quaternionf().fromAxisAngleRad(0, 0, 1,
                    entity.spin(partial) * (float) Math.PI / 180f));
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
