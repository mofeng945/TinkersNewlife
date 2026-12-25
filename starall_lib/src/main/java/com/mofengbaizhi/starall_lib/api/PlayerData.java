package com.mofengbaizhi.starall_lib.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/** Access Forge's death-persistent player data on the game thread. Callers own their keys. */
public final class PlayerData {
    private PlayerData() {}

    /** Returns the existing tag or a detached empty tag. Use getOrCreate for writes. */
    public static CompoundTag read(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static CompoundTag getOrCreate(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
}
