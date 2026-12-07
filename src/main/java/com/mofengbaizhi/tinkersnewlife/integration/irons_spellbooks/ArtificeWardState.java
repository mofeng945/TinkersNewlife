package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

public final class ArtificeWardState {
    private static final Map<ServerPlayer, Ring> FORMING = new WeakHashMap<>();
    private static final Map<ServerPlayer, Ring> ACTIVE = new WeakHashMap<>();
    private static final DustParticleOptions BROWN = dust(.53F, .28F, .14F, .85F);
    public static final double ORBIT_RADIUS = .82;

    public static double orbitHeight(net.minecraft.world.entity.player.Player player) {
        return player.getEyeHeight() - .16;
    }

    private ArtificeWardState() {}

    static void begin(ServerPlayer player, int count) {
        Ring ring = new Ring(player, count, 0, 0, 0);
        FORMING.put(player, ring);
        ring.sync(player, 0);
    }

    static void form(ServerPlayer player, float progress) {
        Ring ring = FORMING.get(player);
        if (ring != null && player.tickCount % 3 == 0) ring.sync(player, Math.min(progress, .99F));
    }

    static void interrupt(ServerPlayer player) {
        Ring ring = FORMING.remove(player);
        if (ring != null) {
            ring.shatter(player);
            Ring active = active(player);
            if (active == null) ring.clear(player);
            else active.sync(player, 1);
        }
    }

    static void activate(ServerPlayer player, int count, float durability, float reduction, int duration) {
        FORMING.remove(player);
        Ring previous = ACTIVE.put(player, new Ring(player, count, durability, reduction, duration));
        if (previous != null) previous.shatter(player);
        ACTIVE.get(player).sync(player, 1);
    }

    static void attack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getAmount() > 0)) return;
        Ring ring = active(player);
        if (ring == null) return;
        int index = ring.firstShield();
        ring.durability[index] -= event.getAmount() * (1 - ring.reduction);
        if (ring.durability[index] <= 0) breakShield(player, ring, index);
        event.setCanceled(true);
        if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
            projectile.discard();
        }
    }

    static void effect(MobEffectEvent.Applicable event) {
        if (event.getResult() == Event.Result.DENY || !(event.getEntity() instanceof ServerPlayer player)
                || event.getEffectInstance().getEffect().getCategory() != MobEffectCategory.HARMFUL) return;
        if (absorbEffect(player)) event.setResult(Event.Result.DENY);
    }

    public static boolean absorbEffect(ServerPlayer player) {
        Ring ring = active(player);
        if (ring == null) return false;
        breakShield(player, ring, ring.firstShield());
        return true;
    }

    private static void breakShield(ServerPlayer player, Ring ring, int index) {
        ring.durability[index] = 0;
        burst(player, ring.center(player, index));
        if (ring.firstShield() == -1) {
            ACTIVE.remove(player);
            if (!FORMING.containsKey(player)) ring.clear(player);
        } else if (!FORMING.containsKey(player)) {
            ring.sync(player, 1);
        }
    }

    private static Ring active(ServerPlayer player) {
        Ring ring = ACTIVE.get(player);
        return ring != null && ring.level == player.level() && player.isAlive()
                && player.level().getGameTime() < ring.expires ? ring : null;
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Ring ring = active(player);
        if (ring == null) {
            Ring expired = ACTIVE.remove(player);
            if (expired != null && !FORMING.containsKey(player)) expired.clear(player);
        } else if (!FORMING.containsKey(player) && player.tickCount % 20 == 0) {
            ring.sync(player, 1);
        }
        Ring forming = FORMING.get(player);
        if (forming != null && (!player.isAlive() || forming.level != player.level()
                || player.level().getGameTime() - forming.lastDraw > 6)) interrupt(player);
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ACTIVE.remove(player);
        FORMING.remove(player);
    }

    private static DustParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions(new Vector3f(r, g, b), size);
    }

    private static void burst(ServerPlayer player, Vec3 center) {
        var level = player.serverLevel();
        level.sendParticles(BROWN, center.x, center.y, center.z, 16, .22, .32, .22, .09);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, .8F, 1F);
    }

    private static final class Ring {
        private final net.minecraft.world.level.Level level;
        private final long started;
        private final long expires;
        private final float[] durability;
        private final float reduction;
        private long lastDraw;

        private Ring(ServerPlayer player, int count, float health, float reduction, int duration) {
            level = player.level();
            started = lastDraw = level.getGameTime();
            expires = started + duration;
            durability = new float[count];
            java.util.Arrays.fill(durability, health);
            this.reduction = reduction;
        }

        private int firstShield() {
            for (int i = 0; i < durability.length; i++) {
                if (durability[i] > 0) return i;
            }
            return -1;
        }

        private double angle(ServerPlayer player, int index) {
            return (player.level().getGameTime() - started) * .055 + Math.PI * 2 * index / durability.length;
        }

        private Vec3 center(ServerPlayer player, int index) {
            double angle = angle(player, index);
            return player.position().add(ORBIT_RADIUS * Math.cos(angle), orbitHeight(player), ORBIT_RADIUS * Math.sin(angle));
        }

        private void sync(ServerPlayer player, float progress) {
            lastDraw = level.getGameTime();
            int mask = 0;
            for (int i = 0; i < durability.length; i++) {
                if (expires == started || durability[i] > 0) mask |= 1 << i;
            }
            send(player, mask, progress);
        }

        private void clear(ServerPlayer player) {
            send(player, 0, 0);
        }

        private void send(ServerPlayer player, int mask, float progress) {
            com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard.send(
                    player, started, durability.length, mask, progress);
        }

        private void shatter(ServerPlayer player) {
            boolean forming = expires == started;
            for (int i = 0; i < durability.length; i++) {
                if (forming || durability[i] > 0) burst(player, center(player, i));
            }
        }

    }
}
