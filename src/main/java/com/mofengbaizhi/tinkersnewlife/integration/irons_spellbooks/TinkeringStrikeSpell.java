package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.ModEffects;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.*;

public final class TinkeringStrikeSpell extends LearnableArtificeSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "tinkering_strike");
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.RARE).setMaxLevel(3).setCooldownSeconds(30).setAllowCrafting(true).build();
    private static final String SNAPSHOT = "tnl_tinkering_strike";
    private static final Map<ServerPlayer, List<Hit>> PENDING = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> APPLYING = new ThreadLocal<>();

    public TinkeringStrikeSpell() { baseManaCost = 20; castTime = 60; }
    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public SpellRarity getRarity(int rank) {
        return rank <= 1 ? SpellRarity.RARE : rank == 2 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
    }
    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return rarity == SpellRarity.LEGENDARY ? 3 : rarity == SpellRarity.EPIC ? 2 : 1;
    }

    private int duration(int rank, LivingEntity caster) {
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(200D * Math.max(1, rank) * getEntityPowerMultiplier(caster))));
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        return List.of(Component.translatable("spell.tinkersnewlife.tinkering_strike.duration",
                Component.literal(String.format(Locale.ROOT, "%.2f", duration(rank, caster) / 20D))
                        .withStyle(ChatFormatting.GREEN)));
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof ServerPlayer && !(data.isCasting() && getSpellId().equals(data.getCastingSpellId()))
                && !caster.hasEffect(ModEffects.TINKERING_STRIKE.get())
                && !caster.getPersistentData().contains(SNAPSHOT) && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player && !player.getPersistentData().contains(SNAPSHOT)) {
            var tag = new CompoundTag();
            tag.put("Main", player.getMainHandItem().save(new CompoundTag()));
            tag.put("Off", player.getOffhandItem().save(new CompoundTag()));
            tag.putString("Source", source.name());
            if (player.addEffect(new MobEffectInstance(ModEffects.TINKERING_STRIKE.get(), duration(rank, player),
                    0, false, false, true))) player.getPersistentData().put(SNAPSHOT, tag);
        }
        super.onCast(level, rank, caster, source, data);
    }

    static void suppressCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getSpell() instanceof TinkeringStrikeSpell
                && event.getEntity().getPersistentData().contains(SNAPSHOT)) event.setCanceled(true);
    }

    static void queue(LivingDamageEvent event) {
        if (Boolean.TRUE.equals(APPLYING.get()) || !Float.isFinite(event.getAmount()) || event.getAmount() <= 0
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !player.hasEffect(ModEffects.TINKERING_STRIKE.get())) return;
        var data = player.getPersistentData();
        if (!data.contains(SNAPSHOT)) return;
        PENDING.computeIfAbsent(player, ignored -> new ArrayList<>())
                .add(new Hit(event.getEntity(), event.getAmount() * .5F, data.getCompound(SNAPSHOT)));
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var hits = PENDING.remove(player);
        if (!(SpellRegistry.getSpell(ID) instanceof TinkeringStrikeSpell spell)) return;
        if (hits != null && player.isAlive()) {
            APPLYING.set(true);
            try {
                for (Hit hit : hits) if (hit.target().isAlive() && hit.target().level() == player.level()) {
                    spell.apply(player, hit);
                }
            } finally {
                APPLYING.remove();
            }
        }
        var data = player.getPersistentData();
        if (!data.contains(SNAPSHOT) || player.hasEffect(ModEffects.TINKERING_STRIKE.get())) return;
        CastSource source = CastSource.valueOf(data.getCompound(SNAPSHOT).getString("Source"));
        data.remove(SNAPSHOT);
        if (!player.isCreative() || io.redspace.ironsspellbooks.config.ServerConfigs.CREATIVE_COOLDOWN.get()) {
            io.redspace.ironsspellbooks.api.magic.MagicHelper.MAGIC_MANAGER.addCooldown(player, spell, source);
        }
    }

    private void apply(ServerPlayer player, Hit hit) {
        var target = hit.target();
        List<ToolHit> tools = new ArrayList<>(2);
        for (InteractionHand hand : InteractionHand.values()) {
            String key = hand == InteractionHand.MAIN_HAND ? "Main" : "Off";
            ToolStack tool = ToolHelper.getToolStack(ItemStack.of(hit.snapshot().getCompound(key)));
            if (tool != null && !tool.isBroken()) {
                tools.add(new ToolHit(tool, new ToolAttackContext(player, player, hand, target, target, false, 1F, false), key));
            }
        }
        try {
            applyHit(player, hit, tools);
        } finally {
            for (ToolHit tool : tools) {
                hit.snapshot().put(tool.key(), tool.stack().createStack().save(new CompoundTag()));
            }
        }
    }

    private void applyHit(ServerPlayer player, Hit hit, List<ToolHit> tools) {
        var target = hit.target();
        float damage = hit.base();
        for (ToolHit tool : tools) {
            for (var entry : tool.stack().getModifierList()) {
                damage = entry.getHook(ModifierHooks.MELEE_DAMAGE)
                        .getMeleeDamage(tool.stack(), entry, tool.context(), hit.base(), damage);
            }
        }
        if (!Float.isFinite(damage) || damage <= 0 || !target.isAlive()) return;
        float knockback = 0;
        for (ToolHit tool : tools) {
            for (var entry : tool.stack().getModifierList()) {
                knockback = entry.getHook(ModifierHooks.MELEE_HIT)
                        .beforeMeleeHit(tool.stack(), entry, tool.context(), damage, knockback, knockback);
            }
        }
        var source = new StrikeDamage(player, this, tools.stream().map(ToolHit::stack).toList());
        float before = target.getHealth();
        if (!target.hurt(source, damage)) return;
        float dealt = Math.max(0, before - target.getHealth());
        if (knockback > 0 && Float.isFinite(knockback) && target.isAlive()) {
            target.knockback(knockback, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
        for (ToolHit tool : tools) {
            for (var entry : tool.stack().getModifierList()) {
                entry.getHook(ModifierHooks.MELEE_HIT).afterMeleeHit(tool.stack(), entry, tool.context(), dealt);
            }
        }
    }

    private static final class StrikeDamage extends SpellDamageSource implements ToolHelper.VirtualToolHit {
        private final List<ToolStack> tools;

        private StrikeDamage(ServerPlayer player, TinkeringStrikeSpell spell, List<ToolStack> tools) {
            super(player, player, null, spell);
            this.tools = tools;
        }

        @Override public List<ToolStack> tools() { return tools; }

        @Override public boolean is(TagKey<DamageType> tag) {
            return tag.equals(DamageTypeTags.BYPASSES_COOLDOWN) || super.is(tag);
        }
    }

    private record Hit(LivingEntity target, float base, CompoundTag snapshot) {}
    private record ToolHit(ToolStack stack, ToolAttackContext context, String key) {}
}
