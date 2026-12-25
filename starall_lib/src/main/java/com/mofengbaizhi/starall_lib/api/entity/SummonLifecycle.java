package com.mofengbaizhi.starall_lib.api.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import java.util.function.BooleanSupplier;

/** The entity supplies its clock, persistence and departure animation. */
public final class SummonLifecycle {
    private SummonLifecycle() {}

    public static boolean expired(LivingEntity owner, long now, long expires) {
        return owner == null || !owner.isAlive() || now >= expires;
    }

    /** Return the next departure age. Age zero starts the animation exactly once. */
    public static int depart(Mob summon, int age, int duration, Runnable start) {
        if (age == 0) start.run();
        if (age >= duration) {
            summon.discard();
            return age;
        }
        return age + 1;
    }

    public record Follow(double start, double stop, double teleport, double speed) {
        public Follow {
            if (stop < 0 || start < stop || teleport < start || speed < 0) throw new IllegalArgumentException("Invalid follow distances or speed");
        }

        public boolean tick(Mob mob, LivingEntity owner, boolean following, boolean sitting, boolean paused,
                            BooleanSupplier teleportNear, BooleanSupplier busy) {
            double distance = mob.distanceToSqr(owner);
            if (sitting || distance <= stop * stop) following = false;
            else if (distance > start * start) following = true;
            if (paused) mob.getNavigation().stop();
            else if (!sitting && distance > teleport * teleport && teleportNear.getAsBoolean()) {
                mob.getNavigation().stop();
                return false;
            } else if (!busy.getAsBoolean()) {
                if (following) mob.getNavigation().moveTo(owner, speed);
                else mob.getNavigation().stop();
            }
            return following;
        }
    }
}
