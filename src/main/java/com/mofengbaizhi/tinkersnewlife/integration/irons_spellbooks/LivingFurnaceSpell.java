package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.network.casting.SyncCooldownPacket;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class LivingFurnaceSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation(TinkersNewlife.MOD_ID, "living_furnace");
    private static final int RECALL_COOLDOWN = 30 * 20;
    private static final DefaultConfig CONFIG = new DefaultConfig()
            .setSchoolResource(ArtificeSchool.ID).setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(5).setCooldownSeconds(30).setAllowCrafting(true).build();

    public LivingFurnaceSpell() {
        baseManaCost = 100;
        castTime = 40;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public AnimationHolder getCastStartAnimation() { return AnimationHolder.none(); }

    @Override public void onClientPreCast(Level level, int rank, LivingEntity caster, InteractionHand hand, MagicData data) {
        if (caster instanceof Player player) LivingFurnaceCastAnimation.play(player);
    }

    static void suppressAutomaticCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getSpell() instanceof LivingFurnaceSpell) event.setCanceled(true);
    }

    @Override public Optional<SoundEvent> getCastFinishSound() { return Optional.of(SoundEvents.ANVIL_LAND); }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        var stats = LivingFurnace.summonStats(rank, getEntityPowerMultiplier(caster));
        return List.of(
                statLine("capacity", stats.capacity() + " mB"),
                statLine("slots", Integer.toString(stats.slots())),
                statLine("speed", String.format(Locale.ROOT, "%.2f%%", stats.meltingSpeed() * 25D)));
    }

    private static MutableComponent statLine(String name, String value) {
        return Component.translatable("spell.tinkersnewlife.living_furnace.stat." + name,
                Component.literal(value).withStyle(ChatFormatting.GREEN));
    }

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
        return caster instanceof Player player && (ignoresCooldown(player) || !data.getPlayerCooldowns().isOnCooldown(this))
                && (!(player instanceof ServerPlayer serverPlayer) || LivingFurnace.hasActiveSummon(serverPlayer)
                    || summonTarget(serverPlayer) != null)
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    private static net.minecraft.core.BlockPos summonTarget(ServerPlayer player) {
        var eye = player.getEyePosition();
        var hit = player.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye,
                eye.add(player.getLookAngle().scale(5)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    private record SummonTarget(net.minecraft.core.BlockPos pos) implements io.redspace.ironsspellbooks.api.spells.ICastData {
        @Override public void reset() {}
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) data.setAdditionalCastData(new SummonTarget(summonTarget(player)));
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public boolean attemptInitiateCast(net.minecraft.world.item.ItemStack stack, int rank, Level level,
                                                 Player player, CastSource source, boolean triggerCooldown, String slot) {
        MagicData data = MagicData.getPlayerMagicData(player);
        if (data.isCasting() && getSpellId().equals(data.getCastingSpellId())) return false;
        return super.attemptInitiateCast(stack, rank, level, player, source, triggerCooldown, slot);
    }

    public static void startCooldown(ServerPlayer player) {
        if (ignoresCooldown(player)) return;
        var spell = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(ID);
        MagicData.getPlayerMagicData(player).getPlayerCooldowns().addCooldown(spell, RECALL_COOLDOWN);
        PacketDistributor.sendToPlayer(player, new SyncCooldownPacket(spell.getSpellId(), RECALL_COOLDOWN));
    }

    private static boolean ignoresCooldown(Player player) {
        return player.isCreative() && !io.redspace.ironsspellbooks.config.ServerConfigs.CREATIVE_COOLDOWN.get();
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player) {
            var target = data.getAdditionalCastData() instanceof SummonTarget aim ? aim.pos() : null;
            switch (LivingFurnace.toggle(player, rank, getEntityPowerMultiplier(player), target)) {
                case FAILED -> player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "spell.tinkersnewlife.living_furnace.unavailable"), true);
                case RECALLED -> startCooldown(player);
                case SUMMONED -> { }
            }
        }
        super.onCast(level, rank, caster, source, data);
    }
}
