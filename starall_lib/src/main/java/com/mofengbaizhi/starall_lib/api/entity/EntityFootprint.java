package com.mofengbaizhi.starall_lib.api.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import java.util.function.ToDoubleFunction;

/** Radius enclosing the body, Forge multipart hitboxes and optional unspawned parts. */
public final class EntityFootprint {
    private EntityFootprint() {}

    public static double radius(Entity entity, ToDoubleFunction<Entity> extraReach) {
        double reach = footprint(entity.getBoundingBox(), entity.getX(), entity.getZ());
        var parts = entity.getParts();
        if (parts != null) {
            for (var part : parts) {
                if (part != null) reach = Math.max(reach, footprint(part.getBoundingBox(), entity.getX(), entity.getZ()));
            }
        }
        return Math.max(reach, extraReach.applyAsDouble(entity));
    }

    private static double footprint(AABB bounds, double x, double z) {
        return Math.hypot(Math.max(Math.abs(bounds.minX - x), Math.abs(bounds.maxX - x)),
                Math.max(Math.abs(bounds.minZ - z), Math.abs(bounds.maxZ - z)));
    }
}
