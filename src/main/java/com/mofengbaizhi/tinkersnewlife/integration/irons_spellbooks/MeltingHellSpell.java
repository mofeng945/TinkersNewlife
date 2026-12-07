package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;

public final class MeltingHellSpell extends LearnableArtificeSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "melting_hell");
    private static final double RANGE = 12;
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.RARE)
            .setMaxLevel(5).setCooldownSeconds(60).setAllowCrafting(true).build();
    private static final int[] DAMAGE = {1, 1, 3, 5, 7};
    private static final int[] CONVERSION = {1, 1, 2, 3, 4};
    private static final int[] SIZE = {3, 5, 5, 9, 9};
    private static final int[] DURATION_TICKS = {100, 140, 140, 200, 300};

    public MeltingHellSpell() {
        baseManaCost = 100;
        manaCostPerLevel = 0;
        castTime = 200;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public AnimationHolder getCastStartAnimation() {
        return new AnimationHolder(new ResourceLocation("tinkersnewlife", "melting_hell_chant"), false);
    }
    @Override public AnimationHolder getCastFinishAnimation() {
        return new AnimationHolder(new ResourceLocation("tinkersnewlife", "melting_hell_release"), false);
    }

    @Override public SpellDamageSource getDamageSource(Entity direct, Entity caster) {
        return new SpellDamageSource(direct, caster, null, this) {
            @Override public boolean is(TagKey<DamageType> tag) {
                return tag.equals(DamageTypeTags.BYPASSES_ARMOR)
                        || tag.equals(DamageTypeTags.BYPASSES_COOLDOWN) || super.is(tag);
            }
        };
    }

    @Override public SpellRarity getRarity(int rank) {
        return rank <= 1 ? SpellRarity.RARE : rank == 2 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
    }

    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return switch (rarity) {
            case COMMON, UNCOMMON, RARE -> 1;
            case EPIC -> 2;
            case LEGENDARY -> 3;
        };
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof ServerPlayer player
                && MeltingHellDomain.target(player, RANGE) != null
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public boolean attemptInitiateCast(ItemStack stack, int rank, Level level, Player player,
                                                 CastSource source, boolean triggerCooldown, String slot) {
        var data = MagicData.getPlayerMagicData(player);
        return !(data.isCasting() && getSpellId().equals(data.getCastingSpellId()))
                && super.attemptInitiateCast(stack, rank, level, player, source, triggerCooldown, slot);
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) {
            var target = MeltingHellDomain.target(player, RANGE);
            data.setAdditionalCastData(target);
            if (target != null && target.entityId() != null
                    && player.serverLevel().getEntity(target.entityId()) instanceof LivingEntity entity) {
                var name = entity.getName().copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                player.displayClientMessage(Component.translatable("spell.tinkersnewlife.melting_hell.target", name)
                        .withStyle(style -> style.withColor(0xB77949)), true);
            }
        }
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public void onServerCastTick(Level level, int rank, LivingEntity caster, MagicData data) {
        super.onServerCastTick(level, rank, caster, data);
        if (level.getGameTime() % 4 == 0 && level instanceof net.minecraft.server.level.ServerLevel world
                && data.getAdditionalCastData() instanceof MeltingHellDomain.Target target
                && target.entityId() != null && world.getEntity(target.entityId()) instanceof LivingEntity entity
                && entity.isAlive()) {
            double spread = entity.getBbWidth() * .35;
            world.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, entity.getX(),
                    entity.getY(.5), entity.getZ(), 8, spread, entity.getBbHeight() * .3, spread, .02);
        }
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player && data.getAdditionalCastData() instanceof MeltingHellDomain.Target target) {
            Stats stats = stats(rank, player);
            MeltingHellDomain.start(this, player, target.resolve(player.serverLevel()), stats.size(), stats.duration(),
                    stats.damage(), stats.conversion());
        }
        super.onCast(level, rank, caster, source, data);
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        Stats stats = stats(rank, caster);
        return List.of(statLine("damage", stats.damage()), statLine("duration", stats.duration() / 20.0));
    }

    private static MutableComponent statLine(String stat, double value) {
        return Component.translatable("spell.tinkersnewlife.melting_hell.stat." + stat,
                Component.literal(String.format(Locale.ROOT, "%.2f", value)).withStyle(ChatFormatting.GREEN));
    }

    private Stats stats(int rank, LivingEntity caster) {
        int index = Math.max(1, Math.min(rank, DAMAGE.length)) - 1;
        double power = getEntityPowerMultiplier(caster);
        int duration = (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(DURATION_TICKS[index] * power)));
        return new Stats(SIZE[index], duration, (float) (DAMAGE[index] * power), CONVERSION[index]);
    }

    private record Stats(int size, int duration, float damage, int conversion) {}
}
