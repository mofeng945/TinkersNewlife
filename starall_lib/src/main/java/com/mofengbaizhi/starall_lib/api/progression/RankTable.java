package com.mofengbaizhi.starall_lib.api.progression;

import java.util.List;

/** One-based unlock curve. Ranks past the table keep the final tier. */
public record RankTable<T>(List<T> tiers) {
    public RankTable {
        tiers = List.copyOf(tiers);
        if (tiers.isEmpty()) throw new IllegalArgumentException("At least one tier is required");
    }

    public T at(int rank) {
        return tiers.get(Math.min(Math.max(1, rank), tiers.size()) - 1);
    }

    public int firstRank(T tier) {
        int index = tiers.indexOf(tier);
        return index < 0 ? 1 : index + 1;
    }
}
