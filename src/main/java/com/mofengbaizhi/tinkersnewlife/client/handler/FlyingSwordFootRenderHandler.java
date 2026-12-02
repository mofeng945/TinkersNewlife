package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordTrailRenderer;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** World-stage sword rendering also runs when a custom player renderer replaces the vanilla model. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFootRenderHandler {
    private FlyingSwordFootRenderHandler() {}

    private static boolean hasFollowUpSword(net.minecraft.world.entity.player.Player player) {
        return !player.level().getEntitiesOfClass(FlyingSwordEntity.class,
                player.getBoundingBox().inflate(96), sword -> sword.isAlive() && sword.isFollowUpFor(player)).isEmpty();
    }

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
            var sword = FlyingSwordCuriosHandler.feetSwordOf(player);
            if (sword.isEmpty() || hasFollowUpSword(player)) continue;
            var frame = FlyingSwordFlightAnimation.frame(player, partial);
            var position = player.getPosition(partial);
            float yaw = FlyingSwordFlightAnimation.swordYaw(player, partial);
            float scale = FlyingSwordFlightAnimation.swordScale(player, partial);
            pose.pushPose();
            try {
                pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
                var trailPosition = position.add(FlyingSwordFlightAnimation.trailOffset(frame, yaw, scale));
                FlyingSwordTrailRenderer.renderRidingTrail(player, trailPosition, pose, buffers, partial);
                // Local +Z follows the sword's heading, independently of the side-on player pose.
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                var offset = frame.offset();
                pose.translate(offset.x, offset.y, offset.z);
                pose.mulPose(Axis.XP.rotationDegrees(frame.pitch()));
                // Original sword art points diagonally along +X/+Y. Align its tip with +Y first.
                pose.mulPose(Axis.ZP.rotationDegrees(frame.bank() + 45));
                pose.scale(1.2f * scale, 1.2f * scale, 1.2f * scale);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(position));
                FlyingSwordModels.renderRiding(sword, pose, buffers, light, OverlayTexture.NO_OVERLAY,
                        level, player.getId());
            } finally {
                pose.popPose();
            }
        }
    }
}
