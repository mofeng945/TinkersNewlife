package com.mofengbaizhi.starall_lib.api.combat;

import net.minecraft.world.entity.LivingEntity;

/** Nested damage scope with caller-defined health accounting and post-hit hooks. */
public abstract class DamageTransaction {
    public record Result(float before, float dealt) {}
    private final ThreadLocal<LivingEntity> current = new ThreadLocal<>();

    public final boolean activeOn(LivingEntity target) { return current.get() == target; }
    protected float health(LivingEntity target) { return target.getHealth(); }
    protected boolean begin(LivingEntity attacker, LivingEntity target) { return false; }
    protected void end(LivingEntity attacker) {}
    protected abstract void hit(LivingEntity attacker, LivingEntity target, float amount);
    protected void onLoss(LivingEntity attacker, LivingEntity target, float amount) {}

    public final Result apply(LivingEntity attacker, LivingEntity target, float amount) {
        boolean cleanup = begin(attacker, target);
        float visible;
        float before;
        try {
            visible = target.getHealth();
            before = health(target);
            LivingEntity previous = current.get();
            current.set(target);
            try {
                hit(attacker, target, amount);
            } finally {
                if (previous == null) current.remove();
                else current.set(previous);
            }
        } finally {
            if (cleanup) end(attacker);
        }
        if (target.getHealth() < visible || target.isDeadOrDying()) onLoss(attacker, target, amount);
        return new Result(before, Math.max(0F, before - health(target)));
    }
}
