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
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SlimeCannonClient {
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
        var type = RenderType.lines();
        var vertices = buffers.getBuffer(type);
        var box = player.getBoundingBox();
        Vec3 point = box.getCenter();
        Vec3 velocity = cannon.launchVelocity(player);
        for (int i = 0; i < 80; i++) {
            Vec3 step = Entity.collideBoundingBox(player, velocity, box, player.level(), List.of());
            if (step.lengthSqr() > 1E-8) {
                var normal = step.normalize().toVector3f();
                Vec3 from = point.subtract(origin);
                Vec3 to = from.add(step);
                vertices.vertex(matrix.pose(), (float) from.x, (float) from.y, (float) from.z)
                        .color(205, 119, 255, 210).normal(matrix.normal(), normal.x, normal.y, normal.z).endVertex();
                vertices.vertex(matrix.pose(), (float) to.x, (float) to.y, (float) to.z)
                        .color(205, 119, 255, 210).normal(matrix.normal(), normal.x, normal.y, normal.z).endVertex();
            }
            if (step.distanceToSqr(velocity) > 1E-8) break;
            point = point.add(step);
            box = box.move(step);
            velocity = SlimeCannon.nextVelocity(velocity);
        }
        buffers.endBatch(type);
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
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), velocity.normalize().toVector3f()));
        pose.mulPose(Axis.YP.rotation((cannon.tickCount + event.getPartialTick()) * .38F));
        pose.translate(0, -.9, 0);
    }
}
