package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordTrailRenderer;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;

/** World-stage attachments also work with custom player renderers. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFootRenderHandler {
    private static final int GUARD_TICKS = 8;
    private static final ArrayDeque<Guard> GUARDS = new ArrayDeque<>();
    private static ClientLevel guardLevel;

    private record Guard(ItemStack sword, Vec3 position, Vec3 direction, long start) {}

    private FlyingSwordFootRenderHandler() {}

    public static void showGuard(ItemStack sword, Vec3 position, Vec3 direction) {
        var level = Minecraft.getInstance().level;
        if (level == null || !FlyingSwordFormation.isSword(sword)) return;
        resetGuards(level);
        if (GUARDS.size() >= 64) GUARDS.removeFirst();
        GUARDS.addLast(new Guard(sword, position, direction, level.getGameTime()));
    }

    private static void resetGuards(ClientLevel level) {
        if (guardLevel != level) {
            GUARDS.clear();
            guardLevel = level;
        }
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
        resetGuards(level);
        long now = level.getGameTime();
        GUARDS.removeIf(guard -> now - guard.start >= GUARD_TICKS);
        for (Guard guard : GUARDS) {
            double age = now - guard.start + partial;
            float scale = (float) (1.15 * Math.max(0, Math.min(1, (GUARD_TICKS - age) / 4)));
            Vec3 offset = guard.position.subtract(camera);
            var direction = guard.direction;
            pose.pushPose();
            try {
                pose.translate(offset.x, offset.y, offset.z);
                FlyingSwordEdgeFlow.renderGuardSparks(pose, buffers, camera.subtract(guard.position), age);
                pose.mulPose(new Quaternionf().rotateTo(new Vector3f(.7071f, .7071f, 0),
                        new Vector3f((float) direction.x, (float) direction.y, (float) direction.z)));
                pose.scale(scale, scale, scale);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(guard.position));
                FlyingSwordModels.renderRiding(guard.sword, pose, buffers, light, OverlayTexture.NO_OVERLAY, level, 0);
            } finally {
                pose.popPose();
            }
        }
        FlyingSwordTrailRenderer.beginRidingFrame(level);
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.isInvisible()) continue;
            var sword = FlyingSwordCuriosHandler.equippedSwordOf(player);
            int held = FlyingSwordFormation.heldCount(player);
            if (sword.isEmpty() && held == 0) continue;
            var frame = FlyingSwordFlightAnimation.frame(player, partial);
            boolean flying = FlyingSwordFlightAnimation.isFlying(player);
            var position = player.getPosition(partial);
            float yaw = FlyingSwordFlightAnimation.swordYaw(player, partial);
            float scale = FlyingSwordFlightAnimation.swordScale(player, partial);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(position));
            pose.pushPose();
            try {
                pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
                boolean equippedOnBack = !sword.isEmpty() && !flying;
                int count = held + (equippedOnBack ? 1 : 0);
                double time = level.getGameTime() + partial;
                if (!sword.isEmpty()) {
                    var trailPosition = position.add(FlyingSwordFlightAnimation.trailOffset(frame, yaw, scale));
                    FlyingSwordTrailRenderer.renderRidingTrail(player, sword, trailPosition, pose, buffers, partial);
                    var offset = flying ? frame.offset() : FlyingSwordFormation.offset(0, count, time);
                    draw(sword, pose, buffers, light, player, offset, yaw, flying ? frame.pitch() : 0,
                            flying ? frame.bank() : FlyingSwordFormation.bank(0, count), flying ? scale : 1);
                }
                for (InteractionHand hand : InteractionHand.values()) {
                    var heldSword = player.getItemInHand(hand);
                    if (!FlyingSwordFormation.isSword(heldSword)) continue;
                    int index = FlyingSwordFormation.heldIndex(player, hand, equippedOnBack);
                    var offset = FlyingSwordFormation.offset(index, count, time);
                    float bank = FlyingSwordFormation.bank(index, count);
                    double angle = Math.toRadians(bank);
                    var restDirection = FlyingSwordFormation.worldOffset(new Vec3(-Math.sin(angle), Math.cos(angle), 0), yaw);
                    var motion = hand == InteractionHand.MAIN_HAND ? FlyingSwordMeleeAnimation.swordPose(player,
                            position.add(FlyingSwordFormation.worldOffset(offset, yaw)), restDirection, partial) : null;
                    if (motion == null) {
                        draw(heldSword, pose, buffers, light, player, offset, yaw, 0, bank, 1);
                    } else {
                        if (motion.direction().lengthSqr() < 1.0e-6) continue;
                        pose.pushPose();
                        try {
                            var point = motion.position().subtract(position);
                            pose.translate(point.x, point.y, point.z);
                            var dir = motion.direction().normalize();
                            pose.mulPose(new Quaternionf().rotateTo(new Vector3f(.7071f, .7071f, 0),
                                    new Vector3f((float) dir.x, (float) dir.y, (float) dir.z)));
                            pose.scale(1.2f, 1.2f, 1.2f);
                            FlyingSwordModels.renderRiding(heldSword, pose, buffers, light, OverlayTexture.NO_OVERLAY, level, player.getId());
                        } finally {
                            pose.popPose();
                        }
                    }
                }
            } finally {
                pose.popPose();
            }
        }
    }

    private static void draw(ItemStack sword, PoseStack pose, MultiBufferSource buffers, int light,
                             Player player, Vec3 offset,
                             float yaw, float pitch, float bank, float scale) {
        pose.pushPose();
        try {
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(offset.x, offset.y, offset.z);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.ZP.rotationDegrees(bank + 45));
            float size = 1.2f * scale;
            pose.scale(size, size, size);
            FlyingSwordModels.renderRiding(sword, pose, buffers, light, OverlayTexture.NO_OVERLAY, player.level(), player.getId());
        } finally {
            pose.popPose();
        }
    }
}
