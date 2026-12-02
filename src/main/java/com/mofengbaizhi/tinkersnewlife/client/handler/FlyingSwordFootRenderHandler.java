package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordTrailRenderer;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** World-stage attachments also work with custom player renderers. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFootRenderHandler {
    private FlyingSwordFootRenderHandler() {}

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        float partial = event.getPartialTick();
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        FlyingSwordTrailRenderer.beginRidingFrame(level);
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.isInvisible()) continue;
            var sword = FlyingSwordCuriosHandler.equippedSwordOf(player);
            if (sword.isEmpty()) continue;
            var frame = FlyingSwordFlightAnimation.frame(player, partial);
            boolean flying = FlyingSwordFlightAnimation.isFlying(player);
            var position = player.getPosition(partial);
            float yaw = FlyingSwordFlightAnimation.swordYaw(player, partial);
            float scale = FlyingSwordFlightAnimation.swordScale(player, partial);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(position));
            var offset = flying ? frame.offset() : FlyingSwordFormation.offset(0, 1, level.getGameTime() + partial);
            pose.pushPose();
            try {
                pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
                var trailPosition = position.add(FlyingSwordFlightAnimation.trailOffset(frame, yaw, scale));
                FlyingSwordTrailRenderer.renderRidingTrail(player, trailPosition, pose, buffers, partial);
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.translate(offset.x, offset.y, offset.z);
                pose.mulPose(Axis.XP.rotationDegrees(flying ? frame.pitch() : 0));
                pose.mulPose(Axis.ZP.rotationDegrees((flying ? frame.bank() : 0) + 45));
                float size = 1.2f * (flying ? scale : 1);
                pose.scale(size, size, size);
                FlyingSwordModels.renderRiding(sword, pose, buffers, light, OverlayTexture.NO_OVERLAY, level, player.getId());
            } finally {
                pose.popPose();
            }
        }
    }
}
