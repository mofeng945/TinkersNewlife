package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

public class FlyingSwordRenderer extends EntityRenderer<FlyingSwordEntity> {

    private static final Vector3f DEFAULT_FORWARD = new Vector3f(0.707f, 0.707f, 0f);

    public FlyingSwordRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /**
     * 永远渲染（参考 SakuraTinker 的 CelestialBladeEntityRenderer 做法）：
     * 拖尾最长 30 格，若实体被视锥剔除，整条光管会突然消失；恒真可保证光管完整。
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

        Vector3f targetDir = null;

        if (waiting) {
            targetDir = new Vector3f(0, 1, 0);
        } else if (entity.isChaseMode() || entity.isFollowUp()) {
            // 追击模式：优先用同步的运动方向（服务端每 tick 更新并同步），避免每帧实体扫描
            Vec3 motion = entity.getDeltaMovement();
            if (motion.lengthSqr() > 0.0001) {
                targetDir = new Vector3f((float) motion.x, (float) motion.y, (float) motion.z).normalize();
            }
        } else {
            // ✅ 普通模式：使用发射时存储的固定方向
            Vec3 launchDir = entity.getLaunchDirection();
            if (launchDir != null && launchDir.lengthSqr() > 0.0001) {
                targetDir = new Vector3f((float) launchDir.x, (float) launchDir.y, (float) launchDir.z).normalize();
            }
        }

        // 如果仍然没有方向，使用运动方向或默认
        if (targetDir == null) {
            Vec3 motion = entity.getDeltaMovement();
            if (motion.lengthSqr() > 0.0001) {
                targetDir = new Vector3f((float) motion.x, (float) motion.y, (float) motion.z).normalize();
            } else {
                targetDir = new Vector3f(0, 0, 1);
            }
        }

        Quaternionf quat = new Quaternionf().rotateTo(DEFAULT_FORWARD, targetDir);
        poseStack.mulPose(quat);

        if (entity.isFollowUp()) {
            poseStack.scale(1.2f, 1.2f, 1.2f);
            com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordModels.renderPhantom(
                    stack, poseStack, buffer, packedLight, entity.level());
        } else {
            poseStack.scale(0.4f, 0.4f, 1.5f);
            var itemRenderer = Minecraft.getInstance().getItemRenderer();
            itemRenderer.renderStatic(stack, ItemDisplayContext.NONE, packedLight, 0,
                    poseStack, buffer, entity.level(), 0);
        }

        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(FlyingSwordEntity entity) {
        return null;
    }
}