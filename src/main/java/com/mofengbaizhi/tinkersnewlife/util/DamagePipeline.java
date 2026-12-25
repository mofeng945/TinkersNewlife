package com.mofengbaizhi.tinkersnewlife.util;

import com.mofengbaizhi.starall_lib.api.NestingGuard;

/** 混沌之流重发、穿透补伤等共用此标记，避免同一次命中重复增幅。 */
public final class DamagePipeline {
    private static final NestingGuard NESTED = new NestingGuard();

    private DamagePipeline() {}

    public static void enter() {
        NESTED.enter();
    }

    /** 与 enter 配对，在 finally 中调用。 */
    public static void exit() {
        NESTED.exit();
    }

    public static boolean isNested() {
        return NESTED.active();
    }

    public static boolean skipNested() {
        return isNested();
    }
}
