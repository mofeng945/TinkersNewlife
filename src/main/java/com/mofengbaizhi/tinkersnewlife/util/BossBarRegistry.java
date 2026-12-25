package com.mofengbaizhi.tinkersnewlife.util;

import com.mofengbaizhi.starall_lib.api.RecentKeys;
import java.time.Duration;
import java.util.UUID;

/**
 * TNL987 ★★ 用户：★"写上血条兜底" ✓
 *
 * <p>★为什么要自己记：★MC 里血条（{@code BossEvent} ✓）
 * ★在**服务端没有任何全局表** ✗，★只有**持有者手里**
 * 的引用 ✓ ⇒ ★想用"有没有血条"判 boss ✓
 * ★就必须自己在血条**创建时**把它的 UUID 记下来 ✓。
 *
 * <p>★用户担心：★"有模组没写标签" ✓ ⇒
 * ★这就是那条兜底（★有血条就算 boss ✓）。
 */
public final class BossBarRegistry {

    private static final RecentKeys<UUID> SEEN = new RecentKeys<>(Duration.ofMinutes(10));

    private BossBarRegistry() {}

    public static void mark(UUID id) {
        SEEN.mark(id);
    }

    public static boolean isBoss(UUID id) {
        return SEEN.contains(id);
    }
}
