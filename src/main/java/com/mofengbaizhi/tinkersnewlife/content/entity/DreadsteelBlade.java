package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.starall_lib.api.physics.SweptBlade;
import net.minecraft.world.phys.Vec3;

/** Shared local geometry for the rendered blade and the server sweep. */
public record DreadsteelBlade(Vec3 forward, Vec3 across, float radius) implements SweptBlade {
    public static final int SEGMENTS = 24;
    private static final double HALF_SPAN = Math.toRadians(76);

    public static DreadsteelBlade of(Vec3 motion, float angle, float width) {
        Vec3 forward = motion.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : motion.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 perpendicular = up.subtract(forward.scale(up.dot(forward)));
        if (perpendicular.lengthSqr() < 1e-6) perpendicular = new Vec3(1, 0, 0).subtract(forward.scale(forward.x));
        perpendicular = perpendicular.normalize();
        double roll = Math.toRadians(angle);
        Vec3 rolled = perpendicular.scale(Math.cos(roll)).add(forward.cross(perpendicular).scale(Math.sin(roll)));
        return new DreadsteelBlade(forward, forward.cross(rolled).normalize(), 1.5f * Math.max(.8f, width));
    }

    public static float taper(float fraction) {
        return (float) Math.pow(Math.sin(Math.PI * fraction), .55);
    }

    public Vec3 inner(float fraction) {
        double angle = HALF_SPAN * (2.0 * fraction - 1);
        return forward.scale(radius * Math.cos(angle)).add(across.scale(radius * Math.sin(angle)));
    }

    public float thickness(float fraction) {
        return radius * (.025f + .30f * taper(fraction));
    }

    @Override public int segments() { return SEGMENTS; }
}
