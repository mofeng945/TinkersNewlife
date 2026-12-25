package com.mofengbaizhi.starall_lib.api.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import java.util.function.Predicate;

/** Apply a player-specific multiplier once, even when the damage source lacks a caster. */
public final class DamageScale {
    @FunctionalInterface public interface Multiplier { float value(ServerPlayer player); }
    private record Hit(LivingEntity target, DamageSource source, boolean scaled) {}
    private final ThreadLocal<Hit> current = new ThreadLocal<>();
    private final Predicate<Entity> applies;
    private final Multiplier multiplier;

    public DamageScale(Predicate<Entity> applies, Multiplier multiplier) {
        this.applies = applies;
        this.multiplier = multiplier;
    }

    public boolean hurt(Entity caster, LivingEntity target, DamageSource source, float amount, boolean scaled) {
        if (!(target instanceof ServerPlayer) || !applies.test(caster)) return target.hurt(source, amount);
        Hit previous = current.get();
        current.set(new Hit(target, source, scaled));
        try {
            return target.hurt(source, amount);
        } finally {
            if (previous == null) current.remove();
            else current.set(previous);
        }
    }

    public boolean handle(LivingDamageEvent event, ServerPlayer victim) {
        Hit hit = current.get();
        boolean scoped = hit != null && hit.target == victim && hit.source == event.getSource();
        if (!scoped && !applies.test(event.getSource().getEntity())) return false;
        if (!scoped || !hit.scaled) event.setAmount(event.getAmount() * multiplier.value(victim));
        return true;
    }
}
