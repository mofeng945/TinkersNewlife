package com.mofengbaizhi.starall_lib.api;

/** One instance per independent reentrant operation. Pair each enter with exit in a finally block. */
public final class NestingGuard {
    private final ThreadLocal<Integer> depth = new ThreadLocal<>();

    public boolean active() {
        return depth.get() != null;
    }

    public void enter() {
        Integer current = depth.get();
        depth.set(current == null ? 1 : current + 1);
    }

    public void exit() {
        Integer current = depth.get();
        if (current == null || current == 1) depth.remove();
        else depth.set(current - 1);
    }
}
