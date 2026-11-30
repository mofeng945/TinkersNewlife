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
        if (level > 0) applyDreadsteelEffect(tool, attacker, target, level);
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
        float speed = 1.2f;

        float bladeAngle = (attacker.getRandom().nextFloat() * 2f - 1f) * 55f;
        var slash = DreadsteelSlashEntity.singleSwing(attacker.level(), attacker, damage, piercing, width,
                WEAKNESS_DURATION * 20, BLINDNESS_DURATION * 20, WITHER_DURATION * 20, bladeAngle);
        attacker.level().addFreshEntity(slash);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_DURATION * 20, 1));
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_DURATION * 20, 0));
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER_DURATION * 20, 1));
    }
}