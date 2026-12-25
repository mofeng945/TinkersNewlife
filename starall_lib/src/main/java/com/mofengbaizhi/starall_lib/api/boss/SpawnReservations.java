package com.mofengbaizhi.starall_lib.api.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-dimension positions survive chunk unload. Release on permanent removal. */
public class SpawnReservations extends SavedData {
    private final Map<UUID, Vec3> positions = new HashMap<>();
    private final String key;
    protected SpawnReservations(String key) { this.key = key; }

    protected void readPositions(CompoundTag tag) {
        for (Tag entry : tag.getList(key, Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            if (row.hasUUID("Id")) positions.put(row.getUUID("Id"), new Vec3(row.getDouble("X"), row.getDouble("Y"), row.getDouble("Z")));
        }
    }

    @Override public CompoundTag save(CompoundTag tag) {
        var rows = new ListTag();
        positions.forEach((id, pos) -> {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            row.putDouble("X", pos.x);
            row.putDouble("Y", pos.y);
            row.putDouble("Z", pos.z);
            rows.add(row);
        });
        tag.put(key, rows);
        return tag;
    }

    public void update(UUID id, Vec3 position) {
        if (!position.equals(positions.put(id, position))) setDirty();
    }

    public void release(UUID id) {
        if (positions.remove(id) != null) setDirty();
    }

    public boolean occupied(ServerLevel level, Vec3 position, UUID except, double radius) {
        for (var entry : positions.entrySet()) {
            if (entry.getKey().equals(except)) continue;
            var live = level.getEntity(entry.getKey());
            Vec3 other = live == null ? entry.getValue() : live.position();
            if (position.distanceToSqr(other) <= radius * radius) return true;
        }
        return false;
    }
}
