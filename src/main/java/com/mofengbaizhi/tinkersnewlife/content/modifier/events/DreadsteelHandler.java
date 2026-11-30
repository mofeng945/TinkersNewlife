package com.mofengbaizhi.tinkersnewlife.content.modifier.events;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class DreadsteelHandler {

    private static final ModifierId DREADSTEEL = new ModifierId(new ResourceLocation(TinkersNewlife.MOD_ID, "dreadsteel"));

    private static final int PIERCING_BASE = 3;
    private static final int WEAKNESS_DURATION = 5;
    private static final int BLINDNESS_DURATION = 4;
    private static final int WITHER_DURATION = 3;
    private static final java.util.Map<java.util.UUID, Long> LAST_SLASH = new java.util.HashMap<>();

    private static void launchFullCharge(net.minecraft.server.level.ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()
                || player.getAttackStrengthScale(.5f) <= .9f) return;
        long now = player.level().getGameTime();
        if (LAST_SLASH.getOrDefault(player.getUUID(), Long.MIN_VALUE) == now) return;
        ToolStack tool = ToolHelper.getToolStack(player.getMainHandItem());
        int level = ToolHelper.getActiveModifierLevel(tool, DREADSTEEL);
        if (level <= 0) return;
        float damage = tool.getStats().get(ToolStats.ATTACK_DAMAGE) * (1 + level * .1f);
        float width = 1.2f + level * .3f;
        float angle = (player.getRandom().nextFloat() * 2f - 1f) * 48f;
        var slash = DreadsteelSlashEntity.singleSwing(player.level(), player, damage, PIERCING_BASE + level, width,
                WEAKNESS_DURATION * 20, BLINDNESS_DURATION * 20, WITHER_DURATION * 20, angle);
        if (player.level().addFreshEntity(slash)) {
            LAST_SLASH.put(player.getUUID(), now);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.sounds.SoundEvents.TRIDENT_THROW, player.getSoundSource(), .9f, 1f);
            player.resetAttackStrengthTicker();
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onEmptySwing(PlayerInteractEvent.LeftClickEmpty event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof net.minecraft.client.player.LocalPlayer player)) return;
        ToolStack tool = ToolHelper.getToolStack(player.getMainHandItem());
        if (ToolHelper.getActiveModifierLevel(tool, DREADSTEEL) > 0) {
            TinkersNewlife.CHANNEL.sendToServer(new EmptySwing());
        }
    }

    public static final class EmptySwing {
        public EmptySwing() {}
        public EmptySwing(FriendlyByteBuf ignored) {}
        public void encode(FriendlyByteBuf ignored) {}
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> {
                var sender = context.getSender();
                if (sender != null) launchFullCharge(sender);
            });
            context.setPacketHandled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (attacker.level().isClientSide) return;
        LivingEntity target = event.getEntity();
        if (target == attacker) return;

        // ⭐ 统一取工具：玩家近战/弹射双路径+咒力核心兜底；怪物只查主手
        ToolStack tool = ToolHelper.getCombatToolWith(event.getSource(), attacker, DREADSTEEL);
        if (tool == null) return;

        int level = ToolHelper.getActiveModifierLevel(tool, DREADSTEEL);
        if (level <= 0) return;
        // LivingAttackEvent runs inside Player#attack before the vanilla ticker reset.
        // Require a direct player melee source and vanilla's strong-hit threshold f2 > .9.
        if (attacker instanceof net.minecraft.server.level.ServerPlayer player
                && event.getSource().getDirectEntity() == player
                && player.getAttackStrengthScale(.5f) > .9f) {
            float damage = tool.getStats().get(ToolStats.ATTACK_DAMAGE) * (1 + level * .1f);
            float width = 1.2f + level * .3f;
            float angle = (player.getRandom().nextFloat() * 2f - 1f) * 48f;
            var slash = DreadsteelSlashEntity.singleSwing(player.level(), player, damage, PIERCING_BASE + level, width,
                    WEAKNESS_DURATION * 20, BLINDNESS_DURATION * 20, WITHER_DURATION * 20, angle);
            if (player.level().addFreshEntity(slash)) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        net.minecraft.sounds.SoundEvents.TRIDENT_THROW, player.getSoundSource(), .9f, 1f);
            }
        }
        applyDreadsteelEffect(tool, attacker, target, level);
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult entityHit)) return;
        if (!(com.mofengbaizhi.tinkersnewlife.util.TruePierce.resolveVictim(entityHit.getEntity()) instanceof LivingEntity target)) return;
        if (!(event.getProjectile().getOwner() instanceof LivingEntity attacker)) return;
        if (attacker.level().isClientSide) return;

        // ⭐ 统一取工具（弹射路径 + 校验），主手无武器时兜底取佩戴的咒力核心
        ToolStack tool = ToolHelper.getCombatToolWith(event.getProjectile(), attacker, DREADSTEEL);
        if (tool == null) return;

        int level = ToolHelper.getActiveModifierLevel(tool, DREADSTEEL);
        if (level > 0) applyDreadsteelEffect(tool, attacker, target, level);
    }

    private static void applyDreadsteelEffect(ToolStack tool, LivingEntity attacker, LivingEntity target, int level) {
        float weaponDamage = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
        float damage = weaponDamage * (1 + level * 0.1f);
        int piercing = PIERCING_BASE + level;
        float width = 1.2f + level * 0.3f;
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_DURATION * 20, 1));
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_DURATION * 20, 0));
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER_DURATION * 20, 1));
    }
}