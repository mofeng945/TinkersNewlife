package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Optional;

public final class LivingFurnaceSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation(TinkersNewlife.MOD_ID, "living_furnace");
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(5).setCooldownSeconds(2).setAllowCrafting(true).build();

    public LivingFurnaceSpell() {
        baseManaCost = 40;
        castTime = 20;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public Optional<SoundEvent> getCastFinishSound() { return Optional.of(SoundEvents.ANVIL_LAND); }

    @Override public SpellRarity getRarity(int rank) {
        return switch (rank) {
            case 1 -> SpellRarity.UNCOMMON;
            case 2 -> SpellRarity.RARE;
            case 3 -> SpellRarity.EPIC;
            default -> SpellRarity.LEGENDARY;
        };
    }

    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return switch (rarity) {
            case COMMON, UNCOMMON -> 1;
            case RARE -> 2;
            case EPIC -> 3;
            case LEGENDARY -> 4;
        };
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof net.minecraft.world.entity.player.Player
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player && !LivingFurnace.toggle(player, rank)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "spell.tinkersnewlife.living_furnace.unavailable"), true);
        }
        super.onCast(level, rank, caster, source, data);
    }
}
