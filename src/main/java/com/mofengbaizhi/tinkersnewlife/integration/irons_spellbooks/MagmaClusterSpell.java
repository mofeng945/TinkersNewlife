package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.entity.MagmaClusterBomb;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.MagicHelper;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

public final class MagmaClusterSpell extends LearnableArtificeSpell {
    public static final ResourceLocation ID = TinkersNewlife.prefix("magma_cluster");
    public static final int MAX_SCROLL_LEVEL = 8;
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.COMMON).setMaxLevel(12).setCooldownSeconds(10).setAllowCrafting(true).build();
    private static final SpellRarity[] INKS = {SpellRarity.COMMON, SpellRarity.UNCOMMON, SpellRarity.RARE,
            SpellRarity.EPIC, SpellRarity.LEGENDARY};
    private static final int[] RADII = {3, 4, 5, 6, 8};
    private static final int RECAST_TICKS = 20 * 30;
    private static final Map<ServerPlayer, Volley> VOLLEYS = new WeakHashMap<>();

    public MagmaClusterSpell() { baseManaCost = 60; }
    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.INSTANT; }
    @Override public int getRecastCount(int rank, LivingEntity caster) { return 1; }
    @Override public SpellRarity getRarity(int rank) { return INKS[Math.max(0, Math.min(4, rank - 1))]; }
    @Override public int getMinLevelForRarity(SpellRarity rarity) { return getRarityIndex(rarity) + 1; }

    private static int getRarityIndex(SpellRarity rarity) {
        for (int i = 0; i < INKS.length; i++) if (INKS[i] == rarity) return i;
        return 0;
    }

    private Stats stats(int rank, LivingEntity caster) {
        int level = Math.max(1, Math.min(12, rank));
        int index = Math.min(5, level) - 1;
        float power = getEntityPowerMultiplier(caster);
        power = Float.isFinite(power) ? Math.max(0, power) : 1;
        return new Stats((8 + 2 * index) * power,
                (10 + 5 * index + 10 * Math.max(0, level - 5)) * power, RADII[index] * power, 2 + index);
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        Stats stats = stats(rank, caster);
        return List.of(line("speed", stats.speed()), line("damage", stats.damage()), line("radius", stats.radius()),
                Component.translatable("spell.tinkersnewlife.magma_cluster.count", stats.count()));
    }

    private static MutableComponent line(String key, float value) {
        return Component.translatable("spell.tinkersnewlife.magma_cluster." + key,
                Component.literal(String.format(Locale.ROOT, "%.2f", value)).withStyle(ChatFormatting.GREEN));
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        if (!(caster instanceof ServerPlayer player)) return false;
        Volley volley = VOLLEYS.get(player);
        return volley == null || volley.main() != null && !volley.main().isRemoved() && volley.main().level() == level;
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (!(caster instanceof ServerPlayer player)) return;
        Volley volley = VOLLEYS.get(player);
        if (volley != null) {
            if (volley.main() != null && !volley.main().isRemoved()) {
                VOLLEYS.put(player, new Volley(this, source, null, player.tickCount + MagmaClusterBomb.FUSE + 1));
                volley.main().split(player, this);
            }
        } else {
            Stats stats = stats(rank, player);
            var bomb = ModEntities.MAGMA_CLUSTER_BOMB.get().create(level);
            if (bomb != null) {
                var direction = player.getLookAngle();
                bomb.launch(player, player.getEyePosition().add(direction.scale(.75)), direction.scale(stats.speed() / 20),
                        stats.damage(), stats.radius(), stats.count(), false);
                if (level.addFreshEntity(bomb)) {
                    var recast = new RecastInstance(getSpellId(), rank, 1, RECAST_TICKS, source, null);
                    if (data.getPlayerRecasts().addRecast(recast, data)) {
                        VOLLEYS.put(player, new Volley(this, source, bomb, 0));
                    } else {
                        bomb.discard();
                    }
                }
            }
        }
        super.onCast(level, rank, caster, source, data);
    }

    @Override public void onRecastFinished(ServerPlayer player, RecastInstance recast, RecastResult result,
                                           ICastDataSerializable data) {
        Volley volley = VOLLEYS.get(player);
        if (volley != null && volley.main() == null) return;
        VOLLEYS.remove(player);
        if (volley != null) volley.main().discard();
        super.onRecastFinished(player, recast, result, data);
    }

    static void suppressCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getSpell() instanceof MagmaClusterSpell && VOLLEYS.containsKey(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Volley volley = VOLLEYS.get(player);
        if (volley == null) return;
        if (volley.main() == null && player.tickCount >= volley.finishTick()) {
            finish(player, volley);
        } else if (volley.main() != null && (volley.main().isRemoved() || volley.main().level() != player.level())) {
            cancelRecast(player, volley);
        }
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Volley volley = VOLLEYS.get(player);
        if (volley == null) return;
        if (volley.main() != null) {
            cancelRecast(player, volley);
        } else {
            finish(player, volley);
        }
    }

    private static void cancelRecast(ServerPlayer player, Volley volley) {
        var recasts = MagicData.getPlayerMagicData(player).getPlayerRecasts();
        var instance = recasts.getRecastInstance(volley.spell().getSpellId());
        if (instance != null) {
            recasts.removeRecast(instance, RecastResult.USER_CANCEL);
        } else {
            volley.main().discard();
            finish(player, volley);
        }
    }

    private static void finish(ServerPlayer player, Volley volley) {
        VOLLEYS.remove(player);
        if (!player.isCreative() || ServerConfigs.CREATIVE_COOLDOWN.get()) {
            MagicHelper.MAGIC_MANAGER.addCooldown(player, volley.spell(), volley.source());
        }
    }

    public SpellDamageSource explosionDamage(MagmaClusterBomb bomb, ServerPlayer caster) {
        return new SpellDamageSource(bomb, caster, null, this) {
            @Override public boolean is(TagKey<DamageType> tag) {
                return tag.equals(DamageTypeTags.IS_EXPLOSION) || super.is(tag);
            }
        };
    }

    private record Stats(float speed, float damage, float radius, int count) {}
    private record Volley(MagmaClusterSpell spell, CastSource source, MagmaClusterBomb main, int finishTick) {}
}
