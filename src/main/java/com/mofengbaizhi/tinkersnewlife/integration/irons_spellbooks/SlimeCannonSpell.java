package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Locale;

public final class SlimeCannonSpell extends LearnableArtificeSpell {
    private static final ResourceLocation ID = TinkersNewlife.prefix("slime_cannon");
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.COMMON).setMaxLevel(8).setCooldownSeconds(45).setAllowCrafting(true).build();
    private static final SpellRarity[] INKS = {SpellRarity.COMMON, SpellRarity.UNCOMMON, SpellRarity.RARE,
            SpellRarity.EPIC, SpellRarity.LEGENDARY};

    public SlimeCannonSpell() { baseManaCost = 100; castTime = 100; }
    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public SpellRarity getRarity(int rank) { return INKS[Math.max(0, Math.min(4, rank - 1))]; }
    @Override public int getMinLevelForRarity(SpellRarity rarity) {
        for (int i = 0; i < INKS.length; i++) if (INKS[i] == rarity) return i + 1;
        return 1;
    }

    private int duration(LivingEntity caster) {
        float power = getEntityPowerMultiplier(caster);
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(1200D * (Float.isFinite(power) ? power : 1))));
    }

    private static final int[] LAUNCH_SPEED = {40, 65, 90, 115, 140, 165, 190, 210};

    private int speed(int rank) {
        return LAUNCH_SPEED[Math.max(0, Math.min(LAUNCH_SPEED.length - 1, rank - 1))];
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        return List.of(Component.translatable("spell.tinkersnewlife.slime_cannon.duration", Component.literal(
                        String.format(Locale.ROOT, "%.2f", duration(caster) / 20D)).withStyle(ChatFormatting.GREEN)),
                Component.translatable("spell.tinkersnewlife.slime_cannon.speed", speed(rank)));
    }

    private BlockHitResult aim(LivingEntity caster) {
        var eye = caster.getEyePosition();
        return caster.level().clip(new ClipContext(eye, eye.add(caster.getLookAngle().scale(12)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof ServerPlayer && aim(caster).getType() == HitResult.Type.BLOCK
                && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        data.setAdditionalCastData(new Target(aim(caster).getBlockPos().immutable()));
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer && data.getAdditionalCastData() instanceof Target target
                && level.hasChunkAt(target.pos())) {
            var shape = level.getBlockState(target.pos()).getCollisionShape(level, target.pos());
            if (!shape.isEmpty()) {
                var cannon = ModEntities.SLIME_CANNON.get().create(level);
                if (cannon != null) {
                    cannon.setPos(target.pos().getX() + .5, target.pos().getY() + shape.max(Direction.Axis.Y), target.pos().getZ() + .5);
                    if (level.noCollision(cannon) && level.getWorldBorder().isWithinBounds(cannon.getBoundingBox())) {
                        cannon.initialize(duration(caster), speed(rank) / 20F);
                        level.addFreshEntity(cannon);
                    }
                }
            }
        }
        super.onCast(level, rank, caster, source, data);
    }

    public static void applyImpact(com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon cannon,
                                   ServerPlayer rider, net.minecraft.world.entity.Entity victim, float damage) {
        if (io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(ID) instanceof SlimeCannonSpell spell) {
            victim.hurt(spell.getDamageSource(cannon, rider), damage);
        }
    }

    private record Target(net.minecraft.core.BlockPos pos) implements ICastData {
        @Override public void reset() {}
    }
}
