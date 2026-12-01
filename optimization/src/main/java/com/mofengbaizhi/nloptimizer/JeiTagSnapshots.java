package com.mofengbaizhi.nloptimizer;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import net.minecraft.nbt.CompoundTag;

/** Shared private snapshots. JEI copies them before handing a stack to callers. */
public final class JeiTagSnapshots {
    private static final boolean ENABLED = !Boolean.getBoolean("nloptimizer.disableJeiTagDedup");
    private static final Interner<CompoundTag> TAGS = Interners.newWeakInterner();

    private JeiTagSnapshots() {}

    public static CompoundTag copy(CompoundTag tag) {
        if (tag == null) return null;
        CompoundTag snapshot = tag.copy();
        return ENABLED ? TAGS.intern(snapshot) : snapshot;
    }
}
