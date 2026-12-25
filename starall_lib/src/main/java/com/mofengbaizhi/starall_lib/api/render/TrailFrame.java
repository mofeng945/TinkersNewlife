package com.mofengbaizhi.starall_lib.api.render;

import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.function.Function;

/** Parallel-transport frame for a tube, ordered from newest to oldest sample. */
public record TrailFrame(Vec3[] center, Vec3[] first, Vec3[] second) {
    public static <T> TrailFrame build(List<T> points, Function<T, Vec3> position) {
        int n = points.size();
        if (n < 2) throw new IllegalArgumentException("A trail needs two samples");
        Vec3[] center = new Vec3[n];
        Vec3[] axis1 = new Vec3[n];
        Vec3[] axis2 = new Vec3[n];
        Vec3 ref = null;
        for (int i = 0; i < n; i++) {
            Vec3 p = position.apply(points.get(i));
            center[i] = p;

            Vec3 a = position.apply(points.get(Math.max(0, i - 1)));
            Vec3 b = position.apply(points.get(Math.min(n - 1, i + 1)));
            Vec3 dir = a.subtract(b);
            if (dir.lengthSqr() < 1.0E-8) {
                dir = (i == 0) ? position.apply(points.get(1)).subtract(p) : p.subtract(position.apply(points.get(i - 1)));
            }
            if (dir.lengthSqr() < 1.0E-8) dir = new Vec3(0, 1, 0);
            dir = dir.normalize();

            // 平行传输：把上一个圆环的参考向量投影到新切向的垂面
            if (ref == null) {
                ref = arbitraryPerpendicular(dir);
            } else {
                Vec3 proj = ref.subtract(dir.scale(ref.dot(dir)));
                ref = proj.lengthSqr() < 1.0E-8 ? arbitraryPerpendicular(dir) : proj.normalize();
            }
            axis1[i] = ref;
            axis2[i] = dir.cross(ref).normalize();
        }
        return new TrailFrame(center, axis1, axis2);
    }

    public static Vec3 arbitraryPerpendicular(Vec3 dir) {
        Vec3 refUp = Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 p = dir.cross(refUp);
        if (p.lengthSqr() < 1.0E-8) p = dir.cross(new Vec3(0, 0, 1));
        return p.normalize();
    }

}
