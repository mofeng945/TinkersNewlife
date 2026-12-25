package com.mofengbaizhi.tinkersnewlife.util;

import com.mofengbaizhi.starall_lib.api.combat.DamageScale;
import com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo;
import com.mofengbaizhi.tinkersnewlife.content.handler.ConscienceHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.MomoFavor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Normal hits are adjusted at LivingDamageEvent; true-pierce's health-delta budget must be adjusted before hurt. */
public final class MomoMercy {
    private MomoMercy() {}
    private static final DamageScale SCALE = new DamageScale(MomoMercy::boss, MomoMercy::multiplier);

    public static boolean boss(Entity actor) { return actor instanceof KtuluMomo momo && momo.tnl$isBossForm(); }
    public static float multiplier(ServerPlayer player) {
        return MomoMercyFormula.multiplier(ConscienceHandler.getAlignment(player), MomoFavor.get(player));
    }
    /** Preserve the original damage source (notably anonymous magic and elemental immunities). */
    public static boolean hurt(Entity caster, LivingEntity target, DamageSource source, float amount, boolean scaled) {
        return SCALE.hurt(caster, target, source, amount, scaled);
    }

    public static boolean handle(net.minecraftforge.event.entity.living.LivingDamageEvent event, ServerPlayer victim) {
        return SCALE.handle(event, victim);
    }
}
