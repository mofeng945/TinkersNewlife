package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.MagicHelper;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;

import java.util.List;
import java.util.Locale;

public final class ClayDoubleSpell extends LearnableArtificeSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "clay_double");
    private static final String ACTIVE = "tnl_clay_double";
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.RARE).setMaxLevel(5).setCooldownSeconds(60).setAllowCrafting(true).build();
    private static final int[] INTERVAL = {200, 100, 100, 50, 50};
    private static final int[] COUNT = {5, 10, 10, 10, 15};
    public ClayDoubleSpell() { baseManaCost = 70; castTime = 10; }
    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public AnimationHolder getCastStartAnimation() {
        return new AnimationHolder(new ResourceLocation("tinkersnewlife", "clay_double_cast"), false);
    }
    @Override public SpellRarity getRarity(int rank) {
        return rank <= 1 ? SpellRarity.RARE : rank == 2 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
    }
    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        return rarity == SpellRarity.LEGENDARY ? 3 : rarity == SpellRarity.EPIC ? 2 : 1;
    }

    private record Aim(BlockPos pos) implements ICastData { @Override public void reset() {} }
    private record Stats(float health, int count, int interval, int lifetime) {}

    private Stats stats(int rank, LivingEntity caster) {
        int index = Math.max(1, Math.min(5, rank)) - 1;
        double power = Math.max(0, getEntityPowerMultiplier(caster));
        return new Stats((float) Math.min(1024, Math.max(1, (index + 1) * 10 * power)),
                (int) Math.min(Integer.MAX_VALUE, Math.round(COUNT[index] * power)),
                INTERVAL[index], 400 + index * 200);
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        Stats stats = stats(rank, caster);
        return List.of(line("health", String.format(Locale.ROOT, "%.2f", stats.health()), true),
                line("count", Integer.toString(stats.count()), true),
                line("interval", Double.toString(stats.interval() / 20D), false),
                line("lifetime", Integer.toString(stats.lifetime() / 20), false));
    }

    private static MutableComponent line(String key, String value, boolean green) {
        var number = Component.literal(value);
        if (green) number.withStyle(ChatFormatting.GREEN);
        return Component.translatable("spell.tinkersnewlife.clay_double." + key, number);
    }

    private static BlockPos target(ServerPlayer player) {
        var eye = player.getEyePosition();
        var hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(12)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof ServerPlayer player && (player.getPersistentData().contains(ACTIVE) || target(player) != null)
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) data.setAdditionalCastData(new Aim(target(player)));
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player) {
            if (player.getPersistentData().contains(ACTIVE)) {
                var doubleEntity = find(player);
                if (doubleEntity != null) doubleEntity.beginDeparture();
            } else if (data.getAdditionalCastData() instanceof Aim aim && aim.pos() != null) {
                var pos = aim.pos();
                if (level.hasChunkAt(pos) && level.isInWorldBounds(pos.above()) && level.getWorldBorder().isWithinBounds(pos)) {
                    var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                    ClayDouble entity = shape.isEmpty() ? null : ModEntities.CLAY_DOUBLE.get().create(level);
                    if (entity != null) {
                        entity.moveTo(pos.getX() + .5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + .5, player.getYRot(), 0);
                        if (level.noCollision(entity) && level.isUnobstructed(entity)) {
                            Stats stats = stats(rank, player);
                            entity.initialize(player, stats.health(), stats.lifetime(), stats.interval(), stats.count());
                            if (level.addFreshEntity(entity)) {
                                var state = new CompoundTag();
                                state.putUUID("Entity", entity.getUUID());
                                state.putString("Source", source.name());
                                player.getPersistentData().put(ACTIVE, state);
                            }
                        }
                    }
                }
            }
        }
        super.onCast(level, rank, caster, source, data);
    }

    private static ClayDouble find(ServerPlayer player) {
        var id = player.getPersistentData().getCompound(ACTIVE);
        return id.hasUUID("Entity") && player.serverLevel().getEntity(id.getUUID("Entity")) instanceof ClayDouble entity ? entity : null;
    }

    static void suppressCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getSpell() instanceof ClayDoubleSpell
                && event.getEntity().getPersistentData().contains(ACTIVE)) event.setCanceled(true);
    }
    static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || !player.getPersistentData().contains(ACTIVE)) return;
        var entity = find(player);
        if (entity != null && entity.isAlive()) return;
        var tag = player.getPersistentData();
        CastSource source = CastSource.valueOf(tag.getCompound(ACTIVE).getString("Source"));
        tag.remove(ACTIVE);
        if (!player.isCreative() || io.redspace.ironsspellbooks.config.ServerConfigs.CREATIVE_COOLDOWN.get()) {
            MagicHelper.MAGIC_MANAGER.addCooldown(player, SpellRegistry.getSpell(ID), source);
        }
    }
}
