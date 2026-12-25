package com.mofengbaizhi.starall_lib.api.animation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Per-world animation timeline. Use only on the owning tick/render thread. */
public final class AnimationSessions<W, K, S> {
    public record Frame<S>(S stage, long startedAt) {}
    private final Map<K, Frame<S>> sessions = new HashMap<>();
    private final Runnable reset;
    private W world;

    public AnimationSessions(Runnable reset) { this.reset = reset; }
    public W world() { return world; }
    public void bind(W next) {
        if (world == next) return;
        sessions.clear();
        reset.run();
        world = next;
    }

    public Frame<S> start(K key, S stage, long startedAt) {
        return sessions.put(key, new Frame<>(stage, startedAt));
    }
    public Frame<S> get(K key) { return sessions.get(key); }
    public Frame<S> remove(K key) { return sessions.remove(key); }
    public boolean contains(K key) { return sessions.containsKey(key); }
    public void prune(Predicate<K> expired) { sessions.keySet().removeIf(expired); }
}
