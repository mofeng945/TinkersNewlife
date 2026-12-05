package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

public final class PortableTankSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "portable_tank");
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.RARE)
            .setMaxLevel(1).setCooldownSeconds(5).setAllowCrafting(true).build();

    public PortableTankSpell() {
        baseManaCost = 10;
        castTime = 20;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public SpellRarity getRarity(int rank) { return SpellRarity.RARE; }

    private int capacity(LivingEntity caster) {
        double multiplier = getEntityPowerMultiplier(caster);
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE,
                Math.round(10000D * (Double.isFinite(multiplier) ? multiplier : 1D))));
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        return List.of(Component.translatable("spell.tinkersnewlife.portable_tank.capacity",
                Component.literal(capacity(caster) + " mB").withStyle(ChatFormatting.GREEN)));
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player) PortableTankMenu.open(player, capacity(player));
        super.onCast(level, rank, caster, source, data);
    }
}
