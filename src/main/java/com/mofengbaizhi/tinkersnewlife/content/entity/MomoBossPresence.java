package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.starall_lib.api.boss.SpawnReservations;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Per-dimension reservations. A chunk unload is not the death of its occupant. */
@Mod.EventBusSubscriber(modid = "tinkersnewlife")
public final class MomoBossPresence extends SpawnReservations {
    public MomoBossPresence() { super("Bosses"); }
    private static MomoBossPresence in(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MomoBossPresence::load, MomoBossPresence::new, "tnl_momo_boss_presence");
    }
    private static MomoBossPresence load(CompoundTag tag) {
        var data = new MomoBossPresence();
        data.readPositions(tag);
        return data;
    }

    static void remember(ServerLevel level, KtuluMomo boss) {
        in(level).update(boss.getUUID(), boss.position());
    }
    @SubscribeEvent public static void joining(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof KtuluMomo boss) || !(event.getLevel() instanceof ServerLevel level)) return;
        boss.setPersistenceRequired();
        if (event.loadedFromDisk()) return;
        if (blocked(level, boss.position(), boss.getUUID())) event.setCanceled(true);
    }
    public static boolean blocked(ServerLevel level, Vec3 position, UUID except) {
        return in(level).occupied(level, position, except, 256);
    }
    @SubscribeEvent public static void leaving(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof KtuluMomo boss) || !(event.getLevel() instanceof ServerLevel level)) return;
        var reason = boss.getRemovalReason();
        if (reason == null || reason.shouldSave()) remember(level, boss);
        else in(level).release(boss.getUUID());
    }
}
