package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.PuppetUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Player attack intent and actual aggro are the only automatic pursuit targets. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class FlyingSwordTargets {
    private static final String ATTACKERS = "tnl_flying_sword_attackers";

    private FlyingSwordTargets() {}

    public static boolean canAttack(Player owner, LivingEntity target) {
        return target != owner && target.isAlive() && target.isAttackable()
                && !owner.isAlliedTo(target)
                && !(owner instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                    && PuppetUtil.isAllyOf(target, serverPlayer))
                && !(target instanceof TamableAnimal pet && owner.getUUID().equals(pet.getOwnerUUID()))
                && (!(target instanceof Player other) || owner.canHarmPlayer(other));
    }

    public static boolean canPursue(Player owner, LivingEntity target) {
        if (!canAttack(owner, target)) return false;
        return target.getPersistentData().getCompound(ATTACKERS).getBoolean(owner.getUUID().toString())
                || target instanceof Mob mob && mob.getTarget() == owner
                || target instanceof NeutralMob neutral && owner.getUUID().equals(neutral.getPersistentAngerTarget());
    }

    private static void mark(Player player, LivingEntity target) {
        var attackers = target.getPersistentData().getCompound(ATTACKERS);
        attackers.putBoolean(player.getUUID().toString(), true);
        target.getPersistentData().put(ATTACKERS, attackers);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        if (!event.getEntity().level().isClientSide && event.getTarget() instanceof LivingEntity target
                && canAttack(event.getEntity(), target)) {
            mark(event.getEntity(), target);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDamage(LivingHurtEvent event) {
        if (event.getAmount() > 0 && !event.getEntity().level().isClientSide
                && !com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity.DEALING_DAMAGE.get()
                && event.getSource().getEntity() instanceof Player player && canAttack(player, event.getEntity())) {
            mark(player, event.getEntity());
        }
    }
}
