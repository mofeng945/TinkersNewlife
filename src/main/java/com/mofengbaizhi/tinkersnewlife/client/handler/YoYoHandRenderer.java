package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;
import com.mofengbaizhi.tinkersnewlife.content.item.YoYoItem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class YoYoHandRenderer {
    private YoYoHandRenderer() {}

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || !(event.getItemStack().getItem() instanceof YoYoItem)) return;
        YoYoEntity attack = YoYoEntity.findAttack(player);
        if (attack == null || attack.hand() != event.getHand()
                || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        if (player.isInvisible()) return;

        boolean right = attack.arm(player) == HumanoidArm.RIGHT;
        int sign = right ? 1 : -1;
        float partial = event.getPartialTick();
        var pose = event.getPoseStack();
        var camera = minecraft.gameRenderer.getMainCamera();
        var wrist = attack.handPosition(player, partial).subtract(camera.getPosition());
        Vec3 forward = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot());
        Vec3 rightward = Vec3.directionFromRotation(0, camera.getYRot() + 90);
        Vec3 up = forward.cross(rightward).scale(-1);
        pose.pushPose();
        try {
            pose.translate(wrist.dot(rightward), wrist.dot(up), -wrist.dot(forward));
            pose.mulPose(Axis.YP.rotation(attack.armYaw(partial)));
            pose.mulPose(Axis.XP.rotation(attack.armPitch(partial)));
            pose.translate(sign * 5F / 16F, -10F / 16F, 0);
            if (right) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } finally {
            pose.popPose();
        }
    }
}
