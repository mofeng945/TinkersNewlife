package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.starall_lib.api.data.UuidBindings;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Records the last staff to successfully store each dragon, including across dimensions. */
final class DragonStaffBindings extends UuidBindings {

    static DragonStaffBindings get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                DragonStaffBindings::load, DragonStaffBindings::new, "tnl_dragon_staff_bindings");
    }

    static DragonStaffBindings load(CompoundTag tag) {
        var result = new DragonStaffBindings();
        result.readBindings(tag);
        return result;
    }

    UUID staffOf(UUID dragon) { return lookup(dragon); }
}
