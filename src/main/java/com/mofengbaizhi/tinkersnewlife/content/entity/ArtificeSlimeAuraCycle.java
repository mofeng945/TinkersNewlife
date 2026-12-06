package com.mofengbaizhi.tinkersnewlife.content.entity;

import java.util.HashSet;
import java.util.Set;

/** Block targets already processed in one level's current aura pulse. */
final class ArtificeSlimeAuraCycle {
    private final Set<Long> crops = new HashSet<>();
    private final Set<Long> furnaces = new HashSet<>();
    private long tick = Long.MIN_VALUE;

    void begin(long gameTime) {
        if (tick == gameTime) return;
        tick = gameTime;
        crops.clear();
        furnaces.clear();
    }

    boolean claimCrop(long pos) {
        return crops.add(pos);
    }

    boolean claimFurnace(long pos) {
        return furnaces.add(pos);
    }
}
