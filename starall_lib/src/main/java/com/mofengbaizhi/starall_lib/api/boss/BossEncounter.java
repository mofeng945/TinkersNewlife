package com.mofengbaizhi.starall_lib.api.boss;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;
import java.util.function.IntConsumer;

/** Immutable transition thresholds and boss-bar policy. State belongs to each boss entity. */
public final class BossEncounter {
    private final float[] thresholds;
    private final float range;
    private final int refreshTicks;

    public BossEncounter(float range, int refreshTicks, float... thresholds) {
        this.range = range;
        this.refreshTicks = refreshTicks;
        this.thresholds = thresholds.clone();
        float last = 1;
        for (float value : thresholds) {
            if (!(value >= 0 && value < last)) throw new IllegalArgumentException("Expected descending health fractions");
            last = value;
        }
    }

    public int restore(int saved) { return Math.max(1, Math.min(thresholds.length + 1, saved)); }

    /** Call the hook once for each crossed threshold, even after a single large hit. */
    public int advance(int stage, float fraction, IntConsumer enter) {
        stage = restore(stage);
        while (stage <= thresholds.length && fraction <= thresholds[stage - 1]) enter.accept(++stage);
        return stage;
    }

    public void updateBar(ServerLevel level, LivingEntity boss, ServerBossEvent bar, float health) {
        bar.setProgress(Math.max(0F, Math.min(1F, health / Math.max(1F, boss.getMaxHealth()))));
        bar.setVisible(true);
        for (var player : List.copyOf(bar.getPlayers())) {
            if (player.level() != level || player.distanceTo(boss) > range) bar.removePlayer(player);
        }
        boolean resend = refreshTicks > 0 && level.getGameTime() % refreshTicks == 0;
        for (var player : level.players()) {
            if (player.distanceTo(boss) > range) continue;
            if (resend) bar.removePlayer(player);
            bar.addPlayer(player);
        }
    }
}
