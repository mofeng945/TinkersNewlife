package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordModels;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class FlyingSwordRenderer extends EntityRenderer<FlyingSwordEntity> {

    private static final Vector3f DEFAULT_FORWARD = new Vector3f(0.707f, 0.707f, 0f);

    public FlyingSwordRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /**
     * 永远渲染（参考 SakuraTinker 的 CelestialBladeEntityRenderer 做法）：
     * 拖尾最长 20 格，若实体被视锥剔除，整条光管会突然消失；恒真可保证光管完整。
     */
    @Override
    public boolean shouldRender(FlyingSwordEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                               double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(FlyingSwordEntity entity, float entityYaw, float partialTicks,
                       com.mojang.blaze3d.vertex.PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight) {
        boolean waiting = entity.isFollowUp() && entity.isFollowUpWaiting();
        // 流光拖尾：必须在最开始调用（此时 poseStack 还是「实体本地坐标系」）
        if (!waiting) FlyingSwordTrailRenderer.renderTrail(entity, poseStack, buffer, partialTicks);

        var stack = entity.getItemStack();
        if (stack.isEmpty()) return;

        poseStack.pushPose();

        try {
            Vec3 motion = entity.getDeltaMovement();
            Vector3f targetDir = waiting || motion.lengthSqr() <= 0.0001
                    ? new Vector3f(0, 1, 0) : new Vector3f((float) motion.x, (float) motion.y, (float) motion.z).normalize();
            poseStack.mulPose(new Quaternionf().rotateTo(DEFAULT_FORWARD, targetDir));
            poseStack.scale(1.2f, 1.2f, 1.2f);
            FlyingSwordModels.renderPhantom(stack, entity.getAppearance(), poseStack, buffer,
                    entity.isExplosive() ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : packedLight, entity.level());
        } finally {
            poseStack.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(FlyingSwordEntity entity) {
        return null;
    }
}
