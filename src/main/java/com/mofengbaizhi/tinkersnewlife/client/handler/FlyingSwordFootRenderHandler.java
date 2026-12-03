package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordTrailRenderer;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView.Source;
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

import java.util.LinkedHashMap;
import java.util.Map;

/** World-stage attachments also work with custom player renderers. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFootRenderHandler {
    private static final int GUARD_TICKS = 8;
    private static final Map<GuardKey, Guard> GUARDS = new LinkedHashMap<>();
    private static ClientLevel guardLevel;

    private record GuardKey(int playerId, Source source) {}
    private record Guard(Vec3 position, Vec3 direction, long start) {}

    private FlyingSwordFootRenderHandler() {}

    public static void showGuard(int playerId, Source source, Vec3 position, Vec3 direction) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        resetGuards(level);
        var key = new GuardKey(playerId, source);
        GUARDS.remove(key);
        if (GUARDS.size() >= 64) GUARDS.remove(GUARDS.keySet().iterator().next());
        GUARDS.put(key, new Guard(position, direction, level.getGameTime()));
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
        GUARDS.values().removeIf(guard -> now - guard.start >= GUARD_TICKS);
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
                    var offset = flying ? frame.offset() : FlyingSwordFormation.offset(0, count, time);
                    float pitch = flying ? frame.pitch() : 0;
                    float bank = flying ? frame.bank() : FlyingSwordFormation.bank(0, count);
                    if (!drawGuard(Source.CURIO, sword, pose, buffers, player, position, camera, offset,
                            yaw, pitch, bank, flying ? scale : 1, time)) {
                        var trailPosition = position.add(FlyingSwordFlightAnimation.trailOffset(frame, yaw, scale));
                        FlyingSwordTrailRenderer.renderRidingTrail(player, sword, trailPosition, pose, buffers, partial);
                        draw(sword, pose, buffers, light, player, offset, yaw, pitch, bank, flying ? scale : 1);
                    }
                }
                for (InteractionHand hand : InteractionHand.values()) {
                    var heldSword = player.getItemInHand(hand);
                    if (!FlyingSwordFormation.isSword(heldSword)) continue;
                    int index = FlyingSwordFormation.heldIndex(player, hand, equippedOnBack);
                    var offset = FlyingSwordFormation.offset(index, count, time);
                    float bank = FlyingSwordFormation.bank(index, count);
                    if (drawGuard(Source.forHand(hand), heldSword, pose, buffers, player, position, camera, offset,
                            yaw, 0, bank, 1, time)) continue;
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

    private static boolean drawGuard(Source source, ItemStack sword, PoseStack pose, MultiBufferSource buffers,
                                     Player player, Vec3 origin, Vec3 camera, Vec3 offset,
                                     float yaw, float pitch, float bank, float scale, double time) {
        Guard guard = GUARDS.get(new GuardKey(player.getId(), source));
        if (guard == null) return false;
        double age = time - guard.start;
        Vec3 impact = guard.position.subtract(origin);
        Vec3 home = FlyingSwordFormation.worldOffset(offset, yaw);
        Vec3 localImpact = FlyingSwordFormation.worldOffset(impact, -yaw);
        double side = localImpact.x < 0 ? -1 : 1;
        Vec3 bend = FlyingSwordFormation.worldOffset(new Vec3(side * 1.35, player.getEyeHeight() + .30, 0), yaw);
        var idle = new Quaternionf().rotationY((float) Math.toRadians(-yaw))
                .rotateX((float) Math.toRadians(pitch)).rotateZ((float) Math.toRadians(bank + 45));
        Vec3 direction = guard.direction;
        var intercept = new Quaternionf().rotateTo(new Vector3f(.7071f, .7071f, 0),
                new Vector3f((float) direction.x, (float) direction.y, (float) direction.z));
        int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(guard.position));

        pose.pushPose();
        try {
            pose.translate(impact.x, impact.y, impact.z);
            FlyingSwordEdgeFlow.renderGuardSparks(pose, buffers, camera.subtract(guard.position), age);
        } finally {
            pose.popPose();
        }

        double returning = Math.max(0, Math.min(1, (age - 3) / (GUARD_TICKS - 3)));
        double travel = 1 - returning * returning * (3 - 2 * returning);
        if (age < 3) {
            for (int i = 1; i <= 3; i++) {
                double sample = i / 4.0;
                float opacity = (float) ((.08 + .14 * sample) * (1 - age / 3));
                drawGuardSword(sword, pose, buffers, player, light, home, bend, impact,
                        idle, intercept, sample, scale, opacity);
            }
        }
        drawGuardSword(sword, pose, buffers, player, light, home, bend, impact,
                idle, intercept, travel, scale, 1);
        return true;
    }

    private static void drawGuardSword(ItemStack sword, PoseStack pose, MultiBufferSource buffers,
                                          Player player, int light, Vec3 home, Vec3 bend, Vec3 impact,
                                          Quaternionf idle, Quaternionf intercept, double travel, float scale, float opacity) {
        Vec3 point = home.lerp(bend, travel).lerp(bend.lerp(impact, travel), travel);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(new Quaternionf(idle).slerp(intercept, (float) travel));
            float size = 1.2f * (float) (scale + (1 - scale) * travel);
            pose.scale(size, size, size);
            if (opacity < 1) FlyingSwordModels.renderAfterimage(sword, pose, buffers, light, player.level(), opacity);
            else FlyingSwordModels.renderRiding(sword, pose, buffers, light, OverlayTexture.NO_OVERLAY, player.level(), player.getId());
        } finally {
            pose.popPose();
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
