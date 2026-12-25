package com.mofengbaizhi.starall_lib.api;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Concurrent, process-local sightings. Reads never extend the lifetime of a key. */
public final class RecentKeys<K> {
    private final ConcurrentHashMap<K, Long> seen = new ConcurrentHashMap<>();
    private final AtomicInteger writes = new AtomicInteger();
    private final long lifetime;

    public RecentKeys(Duration lifetime) {
        this.lifetime = lifetime.toNanos();
        if (this.lifetime <= 0) throw new IllegalArgumentException("Lifetime must be positive");
    }

    public void mark(K key) {
        if (key == null) return;
        seen.put(key, System.nanoTime());
        if (seen.size() > 256 && writes.incrementAndGet() % 256 == 0) {
            long now = System.nanoTime();
            seen.entrySet().removeIf(entry -> now - entry.getValue() > lifetime);
        }
    }

    public boolean contains(K key) {
        if (key == null) return false;
        Long time = seen.get(key);
        if (time == null) return false;
        if (System.nanoTime() - time <= lifetime) return true;
        return !seen.remove(key, time) && seen.containsKey(key);
    }
}
