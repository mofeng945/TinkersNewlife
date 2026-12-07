package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Locale;

public final class ArtificeWardSpell extends LearnableArtificeSpell {
    static final ResourceLocation ID = TinkersNewlife.prefix("artifice_ward");
    private static final ResourceLocation SOUL = new ResourceLocation("tconstruct", "liquid_soul");
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.RARE).setMaxLevel(10).setCooldownSeconds(120).setAllowCrafting(true).build();
    private static final int[] COST = {1000, 1500, 2000, 1000, 1000};
    private static final int[] COUNT = {2, 3, 4, 4, 4};
    private static final double[] REDUCTION = {0, .05, .05, .10, .15};
    private static final int[] SECONDS = {20, 30, 30, 45, 45};

    public ArtificeWardSpell() {
        baseManaCost = 80;
        castTime = 30;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public AnimationHolder getCastStartAnimation() {
        return new AnimationHolder(TinkersNewlife.prefix("artifice_ward_cast"), false);
    }

    @Override public SpellRarity getRarity(int rank) {
        return rank <= 1 ? SpellRarity.RARE : rank == 2 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
    }

    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return rarity == SpellRarity.LEGENDARY ? 3 : rarity == SpellRarity.EPIC ? 2 : 1;
    }

    private Stats stats(int rank, LivingEntity caster) {
        int level = Math.max(1, Math.min(10, rank));
        int index = Math.min(5, level) - 1;
        double power = getEntityPowerMultiplier(caster);
        power = Double.isFinite(power) ? Math.max(0, power) : 1;
        int baseHealth = level <= 3 ? 5 + 5 * level : 20 + 5 * Math.max(0, level - 5);
        return new Stats(COST[index], COUNT[index], (float) Math.max(1, baseHealth * power),
                (float) Math.min(.5, REDUCTION[index] * power),
                (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(20D * SECONDS[index] * power))));
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        Stats stats = stats(rank, caster);
        return List.of(line("fluid", stats.cost() + " mB", false),
                line("durability", number(stats.durability()), true),
                line("count", Integer.toString(stats.count()), false),
                line("reduction", number(stats.reduction() * 100D) + "%", true),
                line("duration", number(stats.duration() / 20D), true));
    }

    private static MutableComponent line(String key, String value, boolean scales) {
        MutableComponent amount = Component.literal(value);
        if (scales) amount.withStyle(ChatFormatting.GREEN);
        return Component.translatable("spell.tinkersnewlife.artifice_ward." + key, amount);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static boolean drainSoul(ServerPlayer player, Stats stats, FluidAction action) {
        var fluid = ForgeRegistries.FLUIDS.getValue(SOUL);
        return fluid != null && PortableTankMenu.drainExact(player, new FluidStack(fluid, stats.cost()), action);
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        if (!(caster instanceof ServerPlayer player) || !super.checkPreCastConditions(level, rank, caster, data)) return false;
        if (drainSoul(player, stats(rank, caster), FluidAction.SIMULATE)) return true;
        insufficientSoul(player);
        return false;
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) ArtificeWardState.begin(player, stats(rank, player).count());
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public void onServerCastTick(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) ArtificeWardState.form(player, data.getCastCompletionPercent());
        super.onServerCastTick(level, rank, caster, data);
    }

    @Override public void onServerCastComplete(Level level, int rank, LivingEntity caster, MagicData data, boolean cancelled) {
        if (cancelled && caster instanceof ServerPlayer player) ArtificeWardState.interrupt(player);
        super.onServerCastComplete(level, rank, caster, data, cancelled);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player) {
            Stats stats = stats(rank, caster);
            if (!drainSoul(player, stats, FluidAction.EXECUTE)) {
                ArtificeWardState.interrupt(player);
                insufficientSoul(player);
                return;
            }
            ArtificeWardState.activate(player, stats.count(), stats.durability(), stats.reduction(), stats.duration());
        }
        super.onCast(level, rank, caster, source, data);
    }

    private static void insufficientSoul(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("spell.tinkersnewlife.artifice_ward.insufficient")
                .withStyle(ChatFormatting.RED), true);
    }

    private record Stats(int cost, int count, float durability, float reduction, int duration) {}
}
