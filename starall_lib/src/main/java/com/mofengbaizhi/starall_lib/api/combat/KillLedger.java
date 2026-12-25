package com.mofengbaizhi.starall_lib.api.combat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.projectile.Projectile;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** One kill ledger per policy. The resolver may recognize custom summons or projectiles. */
public final class KillLedger {
    private record Entry(UUID attacker, long tick) {}
    private final Map<UUID, Entry> hits = new ConcurrentHashMap<>();
    private final int ttlTicks;
    private final int pruneThreshold;
    private final Function<Entity, ServerPlayer> resolver;

    public KillLedger(int ttlTicks, int pruneThreshold, Function<Entity, ServerPlayer> resolver) {
        this.ttlTicks = ttlTicks;
        this.pruneThreshold = pruneThreshold;
        this.resolver = resolver;
    }

    public void clear() { hits.clear(); }

    public void remember(@Nullable Entity victim, @Nullable Entity attacker) {
        if (victim == null || attacker == null) return;
        if (victim.level().isClientSide) return;
        ServerPlayer owner = resolver.apply(attacker);
        if (owner == null) return;
        rememberOwner(victim, owner);
    }

    private void rememberOwner(Entity victim, ServerPlayer owner) {
        long now = victim.level().getGameTime();
        hits.put(victim.getUUID(), new Entry(owner.getUUID(), now));
        if (hits.size() > pruneThreshold) prune(now);
    }

    public void credit(@Nullable LivingEntity victim, @Nullable Entity attacker) {
        if (victim == null || attacker == null) return;
        if (victim.level().isClientSide) return;
        try {
            ServerPlayer owner = resolver.apply(attacker);
            if (owner == null) return;
            rememberOwner(victim, owner);
            victim.setLastHurtByPlayer(owner);
            victim.setLastHurtByMob(owner);
        } catch (Throwable ignored) {

        }
    }

    @Nullable
    public ServerPlayer find(@Nullable LivingEntity victim) {
        if (victim == null || victim.level().isClientSide) return null;
        Entry entry = hits.get(victim.getUUID());
        if (entry == null) return null;
        long now = victim.level().getGameTime();

        if (now - entry.tick() > ttlTicks || now < entry.tick()) {
            hits.remove(victim.getUUID(), entry);
            return null;
        }
        MinecraftServer server = victim.level().getServer();
        if (server == null) return null;
        ServerPlayer player = server.getPlayerList().getPlayer(entry.attacker());
        if (player == null) hits.remove(victim.getUUID(), entry);
        return player;
    }

    @Nullable
    public static ServerPlayer playerBehind(@Nullable Entity attacker) {
        if (attacker instanceof ServerPlayer sp) return sp;
        if (attacker instanceof Projectile p && p.getOwner() instanceof ServerPlayer sp) return sp;
        if (attacker instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer sp) return sp;
        return null;
    }

    public void forget(@Nullable Entity victim) {
        if (victim != null) hits.remove(victim.getUUID());
    }

    private void prune(long now) {
        hits.entrySet().removeIf(e -> now - e.getValue().tick() > ttlTicks);
    }
}
