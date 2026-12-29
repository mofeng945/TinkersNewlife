package com.mofengbaizhi.starall_lib.api.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent one-to-one lookup by source UUID. Invalid legacy entries are ignored individually. */
public class UuidBindings extends SavedData {
    private final Map<UUID, UUID> bindings = new HashMap<>();

    protected final void readBindings(CompoundTag tag) {
        for (String key : tag.getAllKeys()) {
            try {
                if (tag.hasUUID(key)) bindings.put(UUID.fromString(key), tag.getUUID(key));
            } catch (IllegalArgumentException ignored) {
                // A malformed UUID must not prevent recovery of other bindings.
            }
        }
    }

    public UUID lookup(UUID source) { return bindings.get(source); }
    public void bind(UUID source, UUID value) {
        if (!value.equals(bindings.put(source, value))) setDirty();
    }
    public void unbind(UUID source, UUID expected) {
        if (bindings.remove(source, expected)) setDirty();
    }
    @Override public CompoundTag save(CompoundTag tag) {
        bindings.forEach((id, value) -> tag.putUUID(id.toString(), value));
        return tag;
    }
}
