package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon;
import com.mofengbaizhi.tinkersnewlife.network.SlimeCannonLaunch;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SlimeCannonClient {
    private static final double TRAJECTORY_LENGTH = 20;
    private static final double DASH_PERIOD = .85;
    private static final double DASH_LENGTH = .49;

    private static float zoom;
    private static float oldZoom;
    private static boolean inSequence;

    private SlimeCannonClient() {}

    @SubscribeEvent public static void camera(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) {
            if (inSequence) mc.options.setCameraType(CameraType.FIRST_PERSON);
            inSequence = false;
            oldZoom = zoom = 0;
            return;
        }
        boolean cannon = mc.player.getVehicle() instanceof SlimeCannon;
        if (!inSequence && !cannon) return;
        oldZoom = zoom;
        zoom = Mth.clamp(zoom + (cannon ? .2F : -.2F), 0, 1);
        inSequence = cannon || oldZoom > 0;
        mc.options.setCameraType(inSequence ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    public static double zoom(Entity camera, double normal) {
        return inSequence && camera == Minecraft.getInstance().player
                ? normal * Mth.lerp(Minecraft.getInstance().getFrameTime(), oldZoom, zoom) : normal;
    }

    public static double cameraHeight(Entity entity, double height) {
        if (entity != Minecraft.getInstance().player || !(entity.getVehicle() instanceof SlimeCannon cannon)
                || cannon.inFlight()) return height;
        Vec3 eye = entity.getEyePosition();
        Vec3 raised = eye.add(0, zoom(entity, 1.05), 0);
        var hit = entity.level().clip(new net.minecraft.world.level.ClipContext(eye, raised,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, entity));
        return height + Math.max(0, hit.getLocation().y - eye.y - .12);
    }

    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (!event.isAttack() || player == null || !(player.getVehicle() instanceof SlimeCannon cannon)) return;
        if (!cannon.inFlight()) TinkersNewlife.CHANNEL.sendToServer(new SlimeCannonLaunch(cannon.getId()));
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void trajectory(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !(player.getVehicle() instanceof SlimeCannon cannon) || cannon.inFlight()) return;
        var origin = event.getCamera().getPosition();
        var matrix = event.getPoseStack().last();
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var vertices = buffers.getBuffer(type);
        var box = player.getBoundingBox();
        Vec3 point = box.getCenter();
        Vec3 velocity = cannon.launchVelocity(player);
        double phase = ((player.level().getGameTime() % 17 + event.getPartialTick()) * .10) % DASH_PERIOD;
        double distance = 0;
        for (int i = 0; i < 80 && distance < TRAJECTORY_LENGTH; i++) {
            Vec3 step = Entity.collideBoundingBox(player, velocity, box, player.level(), List.of());
            double length = step.length();
            if (length > 1E-4) {
                double end = Math.min(distance + length, TRAJECTORY_LENGTH);
                Vec3 direction = step.scale(1 / length);
                Vec3 start = point.subtract(origin);
                Vec3 side = direction.cross(start.add(step.scale(.5))).normalize().scale(.045);
                if (side.lengthSqr() < 1E-8) side = direction.cross(new Vec3(0, 1, 0)).normalize().scale(.045);
                double firstDash = phase + Math.floor((distance - phase) / DASH_PERIOD) * DASH_PERIOD;
                for (double dash = firstDash; dash < end; dash += DASH_PERIOD) {
                    double from = Math.max(distance, dash);
                    double to = Math.min(end, dash + DASH_LENGTH);
                    if (from >= to) continue;
                    Vec3 front = start.add(direction.scale(from - distance));
                    Vec3 back = start.add(direction.scale(to - distance));
                    ribbonVertex(vertices, matrix.pose(), front.subtract(side), 155, 76, 227);
                    ribbonVertex(vertices, matrix.pose(), front.add(side), 155, 76, 227);
                    ribbonVertex(vertices, matrix.pose(), back.add(side), 234, 178, 255);
                    ribbonVertex(vertices, matrix.pose(), back.subtract(side), 234, 178, 255);
                }
                distance = end;
            }
            if (step.distanceToSqr(velocity) > 1E-8) break;
            point = point.add(step);
            box = box.move(step);
            velocity = SlimeCannon.nextVelocity(velocity);
        }
        buffers.endBatch(type);
    }

    private static void ribbonVertex(com.mojang.blaze3d.vertex.VertexConsumer vertices, org.joml.Matrix4f matrix,
                                     Vec3 point, int red, int green, int blue) {
        vertices.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(red, green, blue, 215).endVertex();
    }

    @SubscribeEvent public static void pose(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof SlimeCannon cannon)) return;
        if (!cannon.inFlight()) {
            event.setCanceled(true);
            return;
        }
        Vec3 velocity = cannon.position().subtract(cannon.xOld, cannon.yOld, cannon.zOld);
        if (velocity.lengthSqr() < 1E-8) velocity = cannon.getDeltaMovement();
        if (velocity.lengthSqr() < 1E-8) return;
        var pose = event.getPoseStack();
        pose.translate(0, .9, 0);
        float yaw = (float) Math.atan2(velocity.x, velocity.z);
        float tilt = (float) Math.atan2(velocity.horizontalDistance(), velocity.y);
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.mulPose(Axis.XP.rotation(tilt));
        pose.mulPose(Axis.YP.rotation((cannon.tickCount + event.getPartialTick()) * .38F));
        pose.translate(0, -.9, 0);
    }
}
