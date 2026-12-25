package com.mofengbaizhi.starall_lib.api.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import java.util.Comparator;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class Targeting {
    private Targeting() {}

    public static net.minecraft.world.phys.BlockHitResult aim(LivingEntity caster, double range) {
        var eye = caster.getEyePosition();
        return caster.level().clip(new ClipContext(eye, eye.add(caster.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
    }

    public static net.minecraft.core.BlockPos block(LivingEntity caster, double range) {
        var hit = aim(caster, range);
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    public static boolean enemy(Player owner, LivingEntity target) {
        return target != null && target != owner && target.isAlive() && !owner.isAlliedTo(target)
                && (!(target instanceof Player player) || owner.canHarmPlayer(player));
    }

    /** Prefer the nearest hostile mob. Apply the same caller policy to the recent assist target. */
    public static LivingEntity defend(Mob defender, Player owner, double radius, int assistTicks,
                                      Predicate<LivingEntity> allowed) {
        var mobs = defender.level().getEntitiesOfClass(Mob.class, defender.getBoundingBox().inflate(radius),
                mob -> (mob.getTarget() == owner || mob instanceof NeutralMob neutral && neutral.isAngryAt(owner))
                        && allowed.test(mob));
        if (!mobs.isEmpty()) return mobs.stream().min(Comparator.comparingDouble(defender::distanceToSqr)).orElseThrow();
        LivingEntity recent = owner.getLastHurtMob();
        if (recent == null || owner.tickCount - owner.getLastHurtMobTimestamp() > assistTicks) return null;
        return allowed.test(recent) ? recent : null;
    }

    public static void taunt(Mob decoy, LivingEntity owner, double radius, int limit, Consumer<Mob> accepted) {
        var mobs = decoy.level().getEntitiesOfClass(Mob.class, decoy.getBoundingBox().inflate(radius),
                mob -> mob.isAlive() && mob.getTarget() == owner);
        mobs.sort(Comparator.comparingDouble(decoy::distanceToSqr));
        for (int i = 0; i < Math.min(limit, mobs.size()); i++) {
            Mob mob = mobs.get(i);
            mob.setTarget(decoy);
            if (mob.getTarget() == decoy) accepted.accept(mob);
        }
    }
}
