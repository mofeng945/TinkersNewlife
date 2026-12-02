package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordTrailRenderer;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** World-stage attachments also work with custom player renderers. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFootRenderHandler {
    private FlyingSwordFootRenderHandler() {}

    private static int activePhantoms(Player player) {
        int mask = 0;
        for (var sword : player.level().getEntitiesOfClass(FlyingSwordEntity.class,
                player.getBoundingBox().inflate(96), sword -> sword.isAlive() && sword.isFollowUpFor(player))) {
            mask |= 1 << sword.getPhantomIndex();
        }
        return mask;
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
            var sword = FlyingSwordCuriosHandler.equippedSwordOf(player);
            if (sword.isEmpty()) continue;
            var frame = FlyingSwordFlightAnimation.frame(player, partial);
            boolean flying = FlyingSwordFlightAnimation.isFlying(player);
            int levelCount = FlyingSwordFormation.level(sword);
            int count = levelCount + 1;
            int base = FlyingSwordFormation.baseIndex(levelCount);
            int active = activePhantoms(player);
            var position = player.getPosition(partial);
            float yaw = FlyingSwordFlightAnimation.swordYaw(player, partial);
            float scale = FlyingSwordFlightAnimation.swordScale(player, partial);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(position));
            for (int index = 0; index < count; index++) {
                int phantom = index < base ? index : index - 1;
                if (index != base && (active & (1 << phantom)) != 0) continue;
                boolean ridingSword = flying && index == base;
                int backIndex = flying ? phantom : index;
                int backCount = flying ? levelCount : count;
                var offset = ridingSword ? frame.offset()
                        : FlyingSwordFormation.offset(backIndex, backCount, level.getGameTime() + partial);
                float bank = ridingSword ? frame.bank() : FlyingSwordFormation.bank(backIndex, backCount);
                float swordScale = ridingSword ? scale : 1;
                pose.pushPose();
                try {
                    pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
                    if (index == base) {
                        var trailPosition = position.add(FlyingSwordFlightAnimation.trailOffset(frame, yaw, scale));
                        FlyingSwordTrailRenderer.renderRidingTrail(player, trailPosition, pose, buffers, partial);
                    }
                    pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                    pose.translate(offset.x, offset.y, offset.z);
                    pose.mulPose(Axis.XP.rotationDegrees(ridingSword ? frame.pitch() : 0));
                    pose.mulPose(Axis.ZP.rotationDegrees(bank + 45));
                    pose.scale(1.2f * swordScale, 1.2f * swordScale, 1.2f * swordScale);
                    if (index == base) {
                        FlyingSwordModels.renderRiding(sword, pose, buffers, light, OverlayTexture.NO_OVERLAY, level, player.getId());
                    } else {
                        FlyingSwordModels.renderPhantom(sword, pose, buffers, light, level);
                    }
                } finally {
                    pose.popPose();
                }
            }
        }
    }
}
