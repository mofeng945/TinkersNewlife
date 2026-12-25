package com.mofengbaizhi.starall_lib.api.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

/** Apply immediately on first equip, then renew only near expiration. */
public record PassiveEffect(int duration, int renewBelow, int interval) {
    public PassiveEffect {
        if (interval <= 0 || duration < renewBelow || renewBelow < 0) throw new IllegalArgumentException("Invalid effect timing");
    }

    public void maintain(LivingEntity entity, MobEffect effect, int amplifier) {
        MobEffectInstance current = entity.getEffect(effect);
        if (current != null && (entity.tickCount % interval != 0 || current.getDuration() >= renewBelow)) return;
        entity.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false, true));
    }
}
