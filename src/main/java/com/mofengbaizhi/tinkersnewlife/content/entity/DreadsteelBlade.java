package com.mofengbaizhi.tinkersnewlife.content.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared local geometry for the rendered blade and the server sweep. */
public record DreadsteelBlade(Vec3 forward, Vec3 across, float radius) {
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

    public boolean intersects(AABB box, Vec3 start, Vec3 delta) {
        Vec3 center = box.getCenter().subtract(start);
        for (int i = 0; i < SEGMENTS; i++) {
            float f0 = i / (float) SEGMENTS, f1 = (i + 1) / (float) SEGMENTS;
            Vec3 a = inner(f0).subtract(center), b = inner(f1).subtract(center);
            Vec3 c = b.add(forward.scale(thickness(f1))).add(delta);
            Vec3 d = a.add(forward.scale(thickness(f0))).add(delta);
            if (triangleIntersects(box, a, b, c) || triangleIntersects(box, a, c, d)) return true;
        }
        return false;
    }

    private static final Vec3[] BOX_AXES = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};

    private static boolean triangleIntersects(AABB box, Vec3 a, Vec3 b, Vec3 c) {
        Vec3 ab = b.subtract(a), bc = c.subtract(b), ca = a.subtract(c);
        if (separates(box, a, b, c, ab.cross(bc))) return false;
        for (Vec3 axis : BOX_AXES) {
            if (separates(box, a, b, c, axis) || separates(box, a, b, c, axis.cross(ab))
                    || separates(box, a, b, c, axis.cross(bc)) || separates(box, a, b, c, axis.cross(ca))) return false;
        }
        return true;
    }

    private static boolean separates(AABB box, Vec3 a, Vec3 b, Vec3 c, Vec3 axis) {
        double extent = (Math.abs(axis.x) * box.getXsize() + Math.abs(axis.y) * box.getYsize()
                + Math.abs(axis.z) * box.getZsize()) * .5;
        double p = a.dot(axis), q = b.dot(axis), r = c.dot(axis);
        return Math.min(p, Math.min(q, r)) > extent || Math.max(p, Math.max(q, r)) < -extent;
    }
}
