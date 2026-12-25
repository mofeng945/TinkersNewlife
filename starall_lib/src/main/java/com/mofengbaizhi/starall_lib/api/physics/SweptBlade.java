package com.mofengbaizhi.starall_lib.api.physics;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Supply a local edge curve and thickness profile for a moving blade. */
public interface SweptBlade {
    Vec3 forward();
    Vec3 inner(float fraction);
    float thickness(float fraction);
    int segments();

    default boolean intersects(AABB box, Vec3 start, Vec3 delta) {
        Vec3 center = box.getCenter().subtract(start);
        for (int i = 0; i < segments(); i++) {
            float f0 = i / (float) segments(), f1 = (i + 1) / (float) segments();
            Vec3 a = inner(f0).subtract(center), b = inner(f1).subtract(center);
            Vec3 c = b.add(forward().scale(thickness(f1))).add(delta);
            Vec3 d = a.add(forward().scale(thickness(f0))).add(delta);
            if (triangleIntersects(box, a, b, c) || triangleIntersects(box, a, c, d)) return true;
        }
        return false;
    }

    private static java.util.List<Vec3> axes() {
        return Axes.VALUES;
    }

    final class Axes {
        private Axes() {}
        private static final java.util.List<Vec3> VALUES = java.util.List.of(
                new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1));
    }

    private static boolean triangleIntersects(AABB box, Vec3 a, Vec3 b, Vec3 c) {
        Vec3 ab = b.subtract(a), bc = c.subtract(b), ca = a.subtract(c);
        if (separates(box, a, b, c, ab.cross(bc))) return false;
        for (Vec3 axis : axes()) {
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
