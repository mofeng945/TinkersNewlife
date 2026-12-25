package com.mofengbaizhi.starall_lib.api.boss;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.LivingEntity;

/** Bind a boss's own authoritative health storage to its visible health and bar. */
public interface BossHealth<T extends LivingEntity> {
    float read(T boss);
    float visible(T boss);
    void write(T boss, float health);

    default float current(T boss) {
        float health = read(boss);
        return Float.isFinite(health) ? Math.max(0F, Math.min(health, boss.getMaxHealth())) : 0F;
    }

    default float sync(T boss, ServerBossEvent bar, float health, float previousProgress) {
        if (Math.abs(visible(boss) - health) > .01F) write(boss, health);
        float progress = Math.max(0F, health / boss.getMaxHealth());
        if (Math.abs(progress - previousProgress) <= .0005F || !Float.isFinite(progress)) return previousProgress;
        bar.setProgress(progress);
        return progress;
    }
}
