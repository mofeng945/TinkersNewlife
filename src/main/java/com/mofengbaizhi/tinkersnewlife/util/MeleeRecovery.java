package com.mofengbaizhi.tinkersnewlife.util;

import net.minecraft.world.entity.player.Player;

/** Shared attack-indicator gate for weapons with a full-length recovery animation. */
public final class MeleeRecovery {
    private MeleeRecovery() {}

    public static boolean ready(Player player) {
        return com.mofengbaizhi.starall_lib.api.MeleeRecovery.ready(player);
    }

    public static boolean begin(Player player) {
        return com.mofengbaizhi.starall_lib.api.MeleeRecovery.begin(player);
    }
}
