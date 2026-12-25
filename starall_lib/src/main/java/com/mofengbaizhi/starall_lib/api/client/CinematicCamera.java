package com.mofengbaizhi.starall_lib.api.client;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Client-only camera primitives. The caller owns shot order, time and cancellation. */
public final class CinematicCamera {
    private CinematicCamera() {}

    private static class CameraAccess {
        static final java.lang.reflect.Method POSITION = ObfuscationReflectionHelper.findMethod(
                Camera.class, "m_90584_", double.class, double.class, double.class);
    }

    public static void lookAt(ViewportEvent.ComputeCameraAngles event, Entity viewer, Vec3 eye,
                              Vec3 target, boolean clip) throws ReflectiveOperationException {
        if (clip) {
            var hit = viewer.level().clip(new ClipContext(target, eye, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, viewer));
            if (hit.getType() == HitResult.Type.BLOCK) eye = hit.getLocation().lerp(target, .06);
        }
        Vec3 look = target.subtract(eye);
        CameraAccess.POSITION.invoke(event.getCamera(), eye.x, eye.y, eye.z);
        event.setYaw((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
        event.setRoll(0F);
    }

    public static Vec3 orbit(Vec3 target, double angle, double distance, double rise) {
        return target.add(-Math.sin(angle) * distance, rise, Math.cos(angle) * distance);
    }

    public static double ease(double progress) {
        double t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static double envelope(double age, int fadeIn, int fadeOutStart, int end) {
        return ease(age / fadeIn) * ease((end - age) / (end - fadeOutStart));
    }

    public static int barHeight(int width, int height, double aspect, double weight) {
        return (int) Math.round(Math.max(0, (height - width / aspect) * .5) * weight);
    }
}
