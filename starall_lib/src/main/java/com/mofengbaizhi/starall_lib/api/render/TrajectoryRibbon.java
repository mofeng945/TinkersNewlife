package com.mofengbaizhi.starall_lib.api.render;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.function.UnaryOperator;

/** Camera-relative dashed trajectory. Use the same velocity update as server physics. */
public record TrajectoryRibbon(double maxLength, int maxTicks, double period, double dashLength, double halfWidth) {
    public TrajectoryRibbon {
        if (!(period > 0 && dashLength > 0 && dashLength <= period && halfWidth > 0 && maxLength > 0 && maxTicks > 0)) {
            throw new IllegalArgumentException("Invalid trajectory dimensions");
        }
    }
    @FunctionalInterface public interface Sink {
        void draw(Vec3 front, Vec3 back, Vec3 side);
    }

    public void trace(Entity player, Vec3 origin, Vec3 velocity, double phase, UnaryOperator<Vec3> advance, Sink sink) {
        var box = player.getBoundingBox();
        Vec3 point = box.getCenter();
        double distance = 0;
        for (int i = 0; i < maxTicks && distance < maxLength; i++) {
            Vec3 step = Entity.collideBoundingBox(player, velocity, box, player.level(), List.of());
            double length = step.length();
            if (length > 1E-4) {
                double end = Math.min(distance + length, maxLength);
                Vec3 direction = step.scale(1 / length);
                Vec3 start = point.subtract(origin);
                Vec3 side = direction.cross(start.add(step.scale(.5))).normalize().scale(halfWidth);
                if (side.lengthSqr() < 1E-8) side = direction.cross(new Vec3(0, 1, 0)).normalize().scale(halfWidth);
                double firstDash = phase + Math.floor((distance - phase) / period) * period;
                for (double dash = firstDash; dash < end; dash += period) {
                    double from = Math.max(distance, dash);
                    double to = Math.min(end, dash + dashLength);
                    if (from >= to) continue;
                    Vec3 front = start.add(direction.scale(from - distance));
                    Vec3 back = start.add(direction.scale(to - distance));
                    sink.draw(front, back, side);
                }
                distance = end;
            }
            if (step.distanceToSqr(velocity) > 1E-8) break;
            point = point.add(step);
            box = box.move(step);
            velocity = advance.apply(velocity);
        }
    }
}
