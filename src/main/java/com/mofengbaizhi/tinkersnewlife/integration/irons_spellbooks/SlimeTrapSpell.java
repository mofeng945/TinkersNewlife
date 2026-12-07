package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.CounterSpellEvent;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import java.util.List;
import java.util.Locale;

public final class SlimeTrapSpell extends LearnableArtificeSpell {
    public static final ResourceLocation ID = new ResourceLocation("tinkersnewlife", "slime_trap");
    private static final DefaultConfig CONFIG = new DefaultConfig().setSchoolResource(ArtificeSchool.ID)
            .setMinRarity(SpellRarity.COMMON).setMaxLevel(6).setCooldownSeconds(20).setAllowCrafting(true).build();
    private static final float[] WIDTH = {.8F, 1F, 1.2F, 1.5F, 1.8F, 2F};
    private static final int[] STRUGGLE = {20, 20, 18, 16, 14, 14};

    public SlimeTrapSpell() {
        baseManaCost = 20;
        castTime = 20;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return CONFIG; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public SpellRarity getRarity(int rank) {
        return SpellRarity.values()[Math.max(0, Math.min(4, rank - 1))];
    }
    @Override public int getMinLevelForRarity(SpellRarity rarity) { return rarity.ordinal() + 1; }

    private static Aim aim(Player player) {
        var level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(12));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 limit = block.getLocation();
        var entity = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye, limit,
                new AABB(eye, limit).inflate(1), e -> e instanceof SlimeTrap trap && trap.ownedBy(player),
                eye.distanceToSqr(limit) + .01);
        if (entity != null) return new Aim(null, (SlimeTrap) entity.getEntity());
        if (block.getType() != HitResult.Type.BLOCK) return null;
        var pos = block.getBlockPos();
        for (var trap : level.getEntitiesOfClass(SlimeTrap.class, new AABB(pos).inflate(1),
                trap -> trap.ownedBy(player) && trap.attachedTo(pos))) {
            return new Aim(null, trap);
        }
        return new Aim(pos, null);
    }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return caster instanceof Player player && aim(player) != null && super.checkPreCastConditions(level, rank, caster, data);
    }

    @Override public CastResult canBeCastedBy(int rank, CastSource source, MagicData data, Player player) {
        CastResult result = super.canBeCastedBy(rank, source, data, player);
        if (!result.isSuccess() && result.message != null
                && result.message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents message
                && message.getKey().equals("ui.irons_spellbooks.cast_error_cooldown")
                && isRecall(player)
                && (data.getMana() >= getManaCost(rank) || player.isCreative()
                    && !io.redspace.ironsspellbooks.config.ServerConfigs.CREATIVE_MANA_COST.get())) {
            return new CastResult(CastResult.Type.SUCCESS);
        }
        return result;
    }

    private static boolean isRecall(Player player) {
        Aim target = aim(player);
        return target != null && target.trap() != null;
    }

    @Override public void onServerPreCast(Level level, int rank, LivingEntity caster, MagicData data) {
        if (caster instanceof ServerPlayer player) data.setAdditionalCastData(aim(player));
        super.onServerPreCast(level, rank, caster, data);
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (caster instanceof ServerPlayer player && data.getAdditionalCastData() instanceof Aim target) {
            if (target.trap() != null) {
                if (target.trap().level() == level && target.trap().isAlive()) target.trap().discard();
            } else if (!data.getPlayerCooldowns().isOnCooldown(this)
                    || player.isCreative() && !io.redspace.ironsspellbooks.config.ServerConfigs.CREATIVE_COOLDOWN.get()) {
                var pos = target.pos();
                var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (!shape.isEmpty() && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos)) {
                    var trap = ModEntities.SLIME_TRAP.get().create(level);
                    if (trap != null) {
                        int index = rankIndex(rank);
                        int duration = durationTicks(index, player);
                        trap.setPos(pos.getX() + .5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + .5);
                        trap.initialize(player, pos, WIDTH[index], duration, STRUGGLE[index]);
                        level.addFreshEntity(trap);
                    }
                }
            }
        }
        super.onCast(level, rank, caster, source, data);
    }

    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        int ticks = durationTicks(rankIndex(rank), caster);
        return List.of(Component.translatable("spell.tinkersnewlife.slime_trap.stat.duration",
                Component.literal(String.format(Locale.ROOT, "%.2f", ticks / 20.0)).withStyle(ChatFormatting.GREEN)));
    }

    private static int rankIndex(int rank) {
        return Math.max(1, Math.min(rank, WIDTH.length)) - 1;
    }

    private int durationTicks(int index, LivingEntity caster) {
        long ticks = Math.round(200 * (index + 1) * getEntityPowerMultiplier(caster));
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, ticks));
    }

    static void suppressRecallCooldown(SpellCooldownAddedEvent.Pre event) {
        if (event.getSpell() instanceof SlimeTrapSpell
                && MagicData.getPlayerMagicData(event.getEntity()).getAdditionalCastData() instanceof Aim aim
                && aim.trap() != null) event.setCanceled(true);
    }

    static void counter(CounterSpellEvent event) {
        if (event.target.level().isClientSide) return;
        if (event.target instanceof SlimeTrap trap) trap.discard();
        else if (event.target.getVehicle() instanceof SlimeTrap trap) trap.discard();
        else if (event.caster.getVehicle() instanceof SlimeTrap trap) trap.discard();
    }

    private record Aim(BlockPos pos, SlimeTrap trap) implements ICastData {
        @Override public void reset() {}
    }
}
