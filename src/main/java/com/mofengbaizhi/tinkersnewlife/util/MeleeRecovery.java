package com.mofengbaizhi.tinkersnewlife.util;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Shared attack-indicator gate for weapons with a full-length recovery animation. */
public final class MeleeRecovery {
    private MeleeRecovery() {}

    public static boolean ready(Player player) {
        return !player.isUsingItem() && player.getAttackStrengthScale(0f) >= 1f
                && !player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem());
    }

    public static boolean begin(Player player) {
        if (!ready(player)) return false;
        player.getCooldowns().addCooldown(player.getMainHandItem().getItem(), Math.max(1, Mth.ceil(player.getCurrentItemAttackStrengthDelay())));
        return true;
    }
}
