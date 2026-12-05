package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class MeltingHellSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "melting_hell");
    // Casting stays disabled until the duration, range and casting costs are set.
    private static final int DURATION_TICKS = 0;
    private static final double RANGE = 0;
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.RARE)
            .setMaxLevel(5).setCooldownSeconds(0).setAllowCrafting(true).build();
    private static final int[] DAMAGE = {1, 1, 3, 5, 7};
    private static final int[] CONVERSION = {1, 1, 2, 3, 4};
    private static final int[] SIZE = {3, 5, 5, 9, 9};

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }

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
        return caster instanceof ServerPlayer player && DURATION_TICKS > 0 && RANGE > 0
                && MeltingHellDomain.target(player, RANGE) != null
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player && DURATION_TICKS > 0 && RANGE > 0) {
            var target = MeltingHellDomain.target(player, RANGE);
            if (target != null) {
                int index = Math.max(1, Math.min(rank, DAMAGE.length)) - 1;
                MeltingHellDomain.start(this, player, target, SIZE[index], DURATION_TICKS,
                        (float) (DAMAGE[index] * getEntityPowerMultiplier(player)), CONVERSION[index]);
            }
        }
        super.onCast(level, rank, caster, source, data);
    }
}
