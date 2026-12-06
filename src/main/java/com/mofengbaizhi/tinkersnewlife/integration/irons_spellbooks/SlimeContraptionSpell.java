package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Locale;

/** Presentation and balance data for the spell, pending summon implementation. */
public final class SlimeContraptionSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "slime_contraption");
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.COMMON)
            .setMaxLevel(9).setCooldownSeconds(60).setAllowCrafting(true).build();

    private static final List<Stats> LEVELS = List.of(
            new Stats(5, .5, .5, 30),
            new Stats(10, .75, .75, 30),
            new Stats(20, 1, 1, 45),
            new Stats(20, 1, 1.25, 60),
            new Stats(30, 1.5, 1.25, 60),
            new Stats(40, 2, 1.5, 60),
            new Stats(40, 2, 1.75, 60),
            new Stats(40, 2.25, 2, 75),
            new Stats(50, 2.5, 2, 120));

    public SlimeContraptionSpell() {
        baseManaCost = 80;
        castTime = 80;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }

    @Override public SpellRarity getRarity(int level) {
        return switch (level) {
            case 1 -> SpellRarity.COMMON;
            case 2 -> SpellRarity.UNCOMMON;
            case 3 -> SpellRarity.RARE;
            case 4 -> SpellRarity.EPIC;
            default -> SpellRarity.LEGENDARY;
        };
    }

    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 3;
            case EPIC -> 4;
            case LEGENDARY -> 5;
        };
    }

    Stats stats(int level, LivingEntity caster) {
        Stats base = LEVELS.get(Math.max(1, Math.min(level, LEVELS.size())) - 1);
        double power = getEntityPowerMultiplier(caster);
        return new Stats(base.health(), base.damage() * power, base.speed() * power, base.lifetimeSeconds());
    }

    @Override public List<MutableComponent> getUniqueInfo(int level, LivingEntity caster) {
        Stats stats = stats(level, caster);
        return List.of(
                line("health", Component.literal(Integer.toString(stats.health()))),
                line("damage", multiplier(stats.damage())),
                line("speed", multiplier(stats.speed())),
                line("lifetime", Component.literal(Integer.toString(stats.lifetimeSeconds()))));
    }

    private static MutableComponent line(String stat, Component value) {
        return Component.translatable("spell.tinkersnewlife.slime_contraption.stat." + stat, value);
    }

    private static Component multiplier(double value) {
        return Component.literal(String.format(Locale.ROOT, "×%.2f", value)).withStyle(ChatFormatting.GREEN);
    }

    record Stats(int health, double damage, double speed, int lifetimeSeconds) {}
}
