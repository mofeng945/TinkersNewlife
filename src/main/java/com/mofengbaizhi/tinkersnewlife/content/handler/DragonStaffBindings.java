package com.mofengbaizhi.tinkersnewlife.content.handler;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Records the last staff to successfully store each dragon, including across dimensions. */
final class DragonStaffBindings extends SavedData {
    private final Map<UUID, UUID> bindings = new HashMap<>();

    static DragonStaffBindings get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                DragonStaffBindings::load, DragonStaffBindings::new, "tnl_dragon_staff_bindings");
    }

    static DragonStaffBindings load(CompoundTag tag) {
        var result = new DragonStaffBindings();
        for (String key : tag.getAllKeys()) {
            try {
                if (tag.hasUUID(key)) result.bindings.put(UUID.fromString(key), tag.getUUID(key));
            } catch (IllegalArgumentException ignored) {
                // Skip malformed entries independently.
            }
        }
        return result;
    }

    UUID staffOf(UUID dragon) {
        return bindings.get(dragon);
    }

    void bind(UUID dragon, UUID staff) {
        if (!staff.equals(bindings.put(dragon, staff))) setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag) {
        bindings.forEach((dragon, staff) -> tag.putUUID(dragon.toString(), staff));
        return tag;
    }
}
