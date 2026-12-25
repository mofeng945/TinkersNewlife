package com.mofengbaizhi.starall_lib.api.trade;

import net.minecraft.nbt.CompoundTag;
import java.util.Arrays;

/** Per-slot counters stored on the merchant. Supply a world day or a custom reset epoch. */
public record DailyStock(String dayKey, String countsKey) {
    public int[] snapshot(CompoundTag data, long day) {
        return data.getLong(dayKey) == day ? data.getIntArray(countsKey).clone() : new int[0];
    }

    public int sold(CompoundTag data, long day, int slot) {
        if (slot < 0 || data.getLong(dayKey) != day) return 0;
        int[] counts = data.getIntArray(countsKey);
        return slot < counts.length ? counts[slot] : 0;
    }

    public void recordSale(CompoundTag data, long day, int slot, int size) {
        if (slot < 0 || slot >= size) throw new IndexOutOfBoundsException(slot);
        int[] counts = snapshot(data, day);
        if (counts.length < size) counts = Arrays.copyOf(counts, size);
        counts[slot]++;
        data.putIntArray(countsKey, counts);
        data.putLong(dayKey, day);
    }
}
