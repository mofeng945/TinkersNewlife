package com.mofengbaizhi.tinkersnewlife.content.handler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

final class DragonStaffCircleBounds {
    // Fit the dragon inside the outer ring. The hexagram fills the center of that ring.
    private static final double OUTER_RING_INNER_EDGE = .94 - .095;
    private static final double INITIAL_SCALE = .78;

    private static final ClassValue<List<Field>> ICE_AND_FIRE_PARTS = new ClassValue<>() {
        @Override protected List<Field> computeValue(Class<?> type) {
            List<Field> parts = new ArrayList<>();
            for (Class<?> parent = type; parent != null; parent = parent.getSuperclass()) {
                for (Field field : parent.getDeclaredFields()) {
                    if (field.getType().getSimpleName().equals("EntityDragonPart") && field.trySetAccessible()) {
                        parts.add(field);
                    }
                }
            }
            return List.copyOf(parts);
        }
    };

    private DragonStaffCircleBounds() {}

    /** Fit the entire footprint inside the outer ring at the start of the animation. */
    static float radius(Entity dragon) {
        double reach = footprint(dragon.getBoundingBox(), dragon.getX(), dragon.getZ());
        var parts = dragon.getParts();
        if (parts != null) {
            for (var part : parts) {
                if (part != null) reach = Math.max(reach, footprint(part.getBoundingBox(), dragon.getX(), dragon.getZ()));
            }
        }
        for (Field field : ICE_AND_FIRE_PARTS.get(dragon.getClass())) {
            try {
                if (!(field.get(dragon) instanceof Entity part)) continue;
                // Detached parts have no reliable world coordinates before their first tick.
                Class<?> base = part.getClass();
                while (base != null && !base.getSimpleName().equals("EntityMutlipartPart")) base = base.getSuperclass();
                if (base == null) continue;
                Field offset = base.getDeclaredField("radius");
                if (!offset.trySetAccessible()) continue;
                double width = part.getDimensions(part.getPose()).width;
                double partReach = Math.abs(offset.getFloat(part)) + width / Math.sqrt(2);
                if (Double.isFinite(partReach)) reach = Math.max(reach, partReach);
            } catch (ReflectiveOperationException ignored) {
                // A fork without these fields still uses its body and Forge part bounds.
            }
        }
        return (float) ((reach + Math.max(.3, reach * .06)) / (OUTER_RING_INNER_EDGE * INITIAL_SCALE));
    }

    private static double footprint(AABB bounds, double x, double z) {
        return Math.hypot(Math.max(Math.abs(bounds.minX - x), Math.abs(bounds.maxX - x)),
                Math.max(Math.abs(bounds.minZ - z), Math.abs(bounds.maxZ - z)));
    }
}
