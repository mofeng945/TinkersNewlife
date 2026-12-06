package com.mofengbaizhi.tinkersnewlife.content.entity.ktulu;

import net.minecraft.world.entity.Mob;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** TNL853 obfuscated vitals kernel. */
public final class a {

    private static final long SS = new java.security.SecureRandom().nextLong();
    /** TNL856 ★篡改标志（★命中后血条隐藏 + 免伤 ✓） */
    private static volatile boolean TP = false;
    private static final int NS = 32;
    public static final float C0 = 0.06F;
    public static final int V0 = 30;

    /* TNL855 ★镜像 A：同样是 **MAC 标记的影子值** ✓ */
    private static final long SALT = 0x9E3779B97F4A7C15L;
    private static final long[] H = new long[NS];   // ★掩码血量 ✓
    private static final long[] T = new long[NS];   // ★MAC ✓
    private static final int[] C = new int[NS];     // ★计数器 ✓
    private static final int[] CNT = new int[NS];
    private static final long[] MCAP = new long[NS];  // ★上限（不敏感，可直存 ✓）
    private static final int[] V = new int[NS];
    /** TNL858 ★合法真伤宽限窗口（★到期 tick ✓） */
    /** TNL863 ★出生/换维度宽限（★期间直接采纳当前血，不判也不回弹 ✓） */
    /** TNL865 ★本 tick 已经吃掉的伤害（×1000 ✓） */
    private static final long[] SPENT = new long[NS];
    /** TNL865 ★上次记账的 tick 号（★用于换 tick 时清零预算 ✓） */
    private static final int[] TCK = new int[NS];
    /** TNL863 ★连续硬证据计数（★MAC 失效 ✓） */
    private static final int[] BAD = new int[NS];
    /** TNL863 ★自检连续失败次数 ✓ */
    /** TNL863 ★连续正常次数（★用于自动解除 TP ✓） */
    /** TNL863 ★硬证据阈值（★连续 3 次才算 ✓） */
    private static final int HARD = 3;
    private static final Map<UUID, Integer> S = new ConcurrentHashMap<>();

    // ============================================================
    //  TNL1407 ★★ 内核加强：不信任外部 getHealth / setHealth
    // ============================================================

    /** 我们自己的写血标记（★只有我们的写可以绕过外部预算夹取 ✓） */
    private static volatile boolean INT_WRITE = false;

    /** 标记"接下来这次 setHealth 是我们自己写的" */
    public static void qE(boolean internal) {
        INT_WRITE = internal;
    }

    private static volatile Object RAW_ACC = null;
    private static volatile boolean RAW_ACC_TRIED = false;
    private static volatile java.lang.reflect.Field RAW_ACC_FIELD = null;

    /**
     * ★读"真实同步血量"：直接读 `DATA_HEALTH_ID` ✗
     *
     * <p>⚠ 为什么不走 `getHealth()` ✗：
     * 有的模组会**改写 / 包装 `LivingEntity#getHealth`**（★例如"生命妨害值"那类 ✗
     * 让 `getHealth()` 返回 `min(真血, maxHealth + 自定义delta)` ✓）
     * ⇒ ⭐内核若用它当"当前血量" ⇒ ⭐**权威值被外部牵着走** ✓
     * ⇒ ⭐统一改成读**同步数据本体** ✓（★客户端血条看的就是它 ✓）
     */
    public static float qR(Mob mob) {
        try {
            Object acc = rawAcc();
            if (acc != null) {
                Object v = mob.getEntityData().get(
                        (net.minecraft.network.syncher.EntityDataAccessor<Float>) acc);
                if (v instanceof Float f) {
                    return f;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            return mob.getHealth();
        } catch (Throwable ignored) {
            return 0.0F;
        }
    }

    /**
     * TNL1409 ★★ 直接把血量写进 `DATA_HEALTH_ID` ✗
     *
     * <p>⚠ 为什么不用 `setHealth` ✗：
     * 有的模组会 **改写/包装 `LivingEntity#setHealth`**（★例如把它重定向到自己的"真血"通道 ✓），
     * 于是 ⭐我们调 `setHealth(auth)` **并不会真的写同步数据** ✓
     * ⇒ ⭐客户端血条还是低的 ✗ ⭐权威值却不变 ⇒ ⭐看着"血是负的但永远不死" ✓ ✓。
     * ⇒ ⭐内部写血一律走**同步数据本体** ✓（★客户端血条看的就是它 ✓）。
     */
    public static void qS(Mob mob, float value) {
        float v = value;
        if (!Float.isFinite(v) || v < 0.0F) {
            v = 0.0F;
        }
        try {
            v = Math.min(v, mob.getMaxHealth());
        } catch (Throwable ignored) {
        }
        try {
            Object acc = rawAcc();
            if (acc != null) {
                mob.getEntityData().set(
                        (net.minecraft.network.syncher.EntityDataAccessor<Float>) acc, v);
                mob.hurtMarked = true;
                return;
            }
        } catch (Throwable ignored) {
        }
        // 实在拿不到同步访问器 ⇒ 只能退回原版 setHealth ✓
        try {
            mob.setHealth(v);
            mob.hurtMarked = true;
        } catch (Throwable ignored) {
        }
    }

    // ============================================================
    //  TNL1411 ★中和"血量妨害值"一类的外挂 delta（通用 ✓ 按行为识别，不认模组）
    // ============================================================

    private static volatile java.lang.reflect.Field SD_ITEMS = null;
    private static volatile boolean SD_ITEMS_TRIED = false;
    private static volatile java.lang.reflect.Method DI_ACC = null;
    private static volatile java.lang.reflect.Method DI_VAL = null;

    private static Object sdItems(Object sd) {
        if (!SD_ITEMS_TRIED) {
            SD_ITEMS_TRIED = true;
            for (String n : new String[]{"f_135345_", "itemsById"}) {
                try {
                    java.lang.reflect.Field f = net.minecraft.network.syncher.SynchedEntityData.class
                            .getDeclaredField(n);
                    f.setAccessible(true);
                    SD_ITEMS = f;
                    break;
                } catch (Throwable ignored) {
                }
            }
            try {
                DI_ACC = net.minecraft.network.syncher.SynchedEntityData.DataItem.class
                        .getMethod("m_135396_");
            } catch (Throwable ignored) {
            }
            try {
                DI_VAL = net.minecraft.network.syncher.SynchedEntityData.DataItem.class
                        .getMethod("m_135403_");
            } catch (Throwable ignored) {
            }
        }
        if (SD_ITEMS == null) {
            return null;
        }
        try {
            return SD_ITEMS.get(sd);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * TNL1411 ★中和"显示血量被压低"的外挂 delta ✓
     *
     * <p>⚠ 现象（实测日志 ✓）：⭐`DATA_HEALTH_ID` 与权威值都是 1501.82 ✓
     * 而 `getHealth()` 一路往下走：312 → 25 → -10 → -189 → … → -1610 ✓
     * ⇒ ⭐有模组在 `getHealth` 外面套了 ⭐`min(真血, maxHealth + delta)` ✓
     * ⇒ ⭐delta 存在**另一个 float 同步数据**里 ✓（⭐它的"生命妨害值" ✓）
     *
     * <p>⭐ 通用识别（不认模组名 ✓）：⭐遍历实体的全部 float 同步数据 ✗
     * ⭐若 `maxHealth + 某个 float` 恰好等于 `getHealth()` ✗ ⭐那就是那个 delta ✓
     * ⇒ ⭐把它清零 ✓ ⇒ `getHealth()` 立刻回到真血 ✓。
     */
    public static boolean qT(Mob mob) {
        try {
            float auth = qF(mob);
            float shown = mob.getHealth();
            if (!(shown < auth - 0.5F)) {
                return false;
            }
            float max = mob.getMaxHealth();
            Object items = sdItems(mob.getEntityData());
            if (!(items instanceof java.util.Map<?, ?> map)) {
                return false;
            }
            Object healthAcc = rawAcc();
            boolean fixed = false;
            for (Object di : map.values()) {
                if (di == null || DI_ACC == null || DI_VAL == null) {
                    continue;
                }
                Object acc;
                Object val;
                try {
                    acc = DI_ACC.invoke(di);
                    val = DI_VAL.invoke(di);
                } catch (Throwable ignored) {
                    continue;
                }
                if (!(val instanceof Float f)) {
                    continue;
                }
                if (acc == healthAcc) {
                    continue;
                }
                if (Math.abs((max + f) - shown) <= Math.max(1.0F, Math.abs(shown) * 0.05F)) {
                    try {
                        mob.getEntityData().set(
                                (net.minecraft.network.syncher.EntityDataAccessor<Float>) acc, 0.0F);
                        mob.hurtMarked = true;
                        fixed = true;
                    } catch (Throwable ignored) {
                    }
                }
            }
            return fixed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object rawAcc() {
        if (RAW_ACC_TRIED) {
            return RAW_ACC;
        }
        RAW_ACC_TRIED = true;
        for (String n : new String[]{"f_20961_", "DATA_HEALTH_ID"}) {
            try {
                java.lang.reflect.Field f = net.minecraft.world.entity.LivingEntity.class.getDeclaredField(n);
                f.setAccessible(true);
                RAW_ACC_FIELD = f;
                RAW_ACC = f.get(null);
                break;
            } catch (Throwable ignored) {
            }
        }
        return RAW_ACC;
    }

    private a() {
    }

    private static int k(Mob m) {
        return S.computeIfAbsent(m.getUUID(), u -> {
            synchronized (S) {
                // TNL1141 user: "if two momos are born too close together the health is inherited".
                // The old formula was S.size() % NS, which hands a brand new momo the slot of an
                // existing one as soon as the map is full or a slot was freed -- the newcomer then
                // reads the other momo's masked health. Claim a slot nobody owns instead.
                for (int i = 0; i < NS; i++) {
                    int cand = (S.size() + i) % NS;
                    if (!RDY[cand] || OWN[cand] == null || OWN[cand].equals(u)) {
                        return cand;
                    }
                }
                return S.size() % NS;
            }
        });
    }

    private static long m0(float v) {
        return (long) Math.ceil(v * 1000.0F);
    }

    private static float m1(long v) {
        return v / 1000.0F;
    }

    /** TNL855 ★初始化：两侧镜像都写满血 ✓ */
    /** TNL868 ★只初始化一次（★旧写法每 tick 都重置 ✗） */
    private static final boolean[] RDY = new boolean[NS];
    private static final UUID[] OWN = new UUID[NS];

    public static void q0(Mob mob) {
        try {
            int s0 = k(mob);
            UUID u = mob.getUUID();
            // TNL868 ★★ 修正：旧写法每 tick 都重置 V/RB ✗
            //   ⇒ ★无敌窗永远存不到 1 tick ✗ ★出生宽限永远为真 ✗
            if (RDY[s0] && u.equals(OWN[s0])) {
                return;                       // ★已初始化过 ⇒ 什么都不动 ✓
            }
            if (RDY[s0] && !u.equals(OWN[s0]) && OWN[s0] != null) {
                // ★槽位被新实体占用 ⇒ 重新初始化 ✓
                int ns = (s0 + 1) % NS;
                s0 = ns;
            }
            RDY[s0] = true;
            OWN[s0] = u;
            long mx = m0(mob.getMaxHealth());
            long cp = m0(mob.getMaxHealth() * C0);
            MCAP[s0] = cp;
            V[s0] = 0;
            SPENT[s0] = 0L;
            TCK[s0] = mob.tickCount;
            BAD[s0] = 0;
            wA(s0, mx);
            b.put(s0, mx);
        } catch (Throwable ignored) {
        }
    }


    /**
     * TNL855 ★每 tick：回弹 + 镜像互检（★只改一边就被另一边拉回 ✓）
     * + 确保没有突破限伤（★超出就补回 ✓）。
     */
    public static float q1(Mob mob, int ticks) {
        try {
            int s0 = k(mob);
            long observed = m0(qR(mob));
            long current = mirror(s0, m0(mob.getMaxHealth()), ticks);
            if (V[s0] > 0) {
                V[s0]--;
                if (observed < current) BLOCKED = true;
                return m1(current);
            }
            long auth = Math.max(observed, Math.max(0L, current - MCAP[s0]));
            if (auth != current) storeHealth(s0, auth);
            return m1(auth);
        } catch (Throwable t2) {
            return 0.0F;
        }
    }

    /** TNL855 ★限伤查询（★无敌窗口内一点不吃 ✓） */
    public static float q2(Mob mob, float amt, int ticks) {
        try {
            int s0 = k(mob);
            // TNL865 ★★ 每 tick 总量预算：本 tick 只能吃最大生命的 6% ✓
            //   ★旧写法只限"每次"✗ ⇒ 同一 tick 连打 N 次就 N×6% ✗（★用户实测灰白之墨一次 117 ✓）
            if (TCK[s0] != ticks) {
                TCK[s0] = ticks;
                SPENT[s0] = 0L;
            }
            long budget = MCAP[s0] - SPENT[s0];
            if (budget < 0L) {
                budget = 0L;
            }
            long want = m0(amt);
            if (want > budget) {
                want = budget;                    // ★超出预算就截断 ✓
                if (ticks - LQ > 40) {
                    LQ = ticks;
                    com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                            "TNL865 per tick damage budget clamped: want={} allowed={} spent={} cap={}",
                            m1(m0(amt)), m1(want), m1(SPENT[s0]), m1(MCAP[s0]));
                }
            }
            long gg = V[s0] > 0 ? 0L : Math.max(0L, want);
            // TNL911 ★★ 关键：★闸门返回 0 且窗还在 ⇒ ★就是"被挡下" ✓
            //   ★用户日志证据：★[GATE] gate=0.0 jInv=12/16/19 ✓
            //   ★而旧写法把置位错插在了 q9 里 ✗
            //     ⇒ ★窗内挡刀（★走 q2 ✗）时标志永远不亮 ✗
            if (gg <= 0L && V[s0] > 0) {
                BLOCKED = true;
            }
            return m1(gg);
        } catch (Throwable t2) {
            return 0.0F;
        }
    }


    /** TNL855 ★记账：两侧镜像同步扣血（★正规路线 ✓）+ 进入无敌 ✓ */
    public static void q3(Mob mob, float amt) {
        try {
            int s0 = k(mob);
            long x = m0(amt);
            debitHealth(mob, s0, x);
            V[s0] = V0;
            long spent = SPENT[s0] + x;
            SPENT[s0] = Math.min(MCAP[s0], spent);   // TNL865 ★记进本 tick 预算 ✓
        } catch (Throwable ignored) {
        }
    }

    /**
     * TNL1144 ★★ 按本系统自己的规矩接一记“作弊秒杀”：
     *
     * <p>★宇宙剑会 `hurt(Float.MAX_VALUE)` ⇒ ★我们先**把它按单 tick 预算截断**，
     * 并用 `q3` 记一笔账 ✓ —— ★`q3` 会把 `V[s0]` 打开 30 tick ✓
     * ⇒ ★紧接着它那句 `setHealth(0)` 就落在**窗口内**✓
     * ⇒ ★`qD` 自然会把它拦成权威值 ✓（★完全不动外围逻辑 ✓）
     *
     * @return ★本 tick 允许吃掉的伤害（★单 tick 预算 ✓）
     */
    public static float qI(Mob mob, float amount) {
        try {
            int s0 = k(mob);
            long want = m0(amount);
            if (TCK[s0] != mob.tickCount) {
                TCK[s0] = mob.tickCount;
                SPENT[s0] = 0L;
            }
            long budget = MCAP[s0] - SPENT[s0];
            if (budget < 0L) {
                budget = 0L;
            }
            long allowed = Math.min(want, budget);
            q3(mob, m1(allowed));          // ★记账 + 打开 V 窗口 ✓
            return m1(allowed);
        } catch (Throwable ignored) {
            return 0.0F;
        }
    }

    /** TNL855 ★注销 ✓ */
    public static void q4(Mob mob) {
        try {
            S.remove(mob.getUUID());
        } catch (Throwable ignored) {
        }
    }


    // ==================== TNL855 ★镜像互保（MAC 标记 ✓） ====================

    private static long key(int c, long salt) {
        long x = salt + (long) c * 0x9E3779B97F4A7C15L;
        x ^= x >>> 33;
        x *= 0xFF51AFD7ED558CCDL;
        x ^= x >>> 33;
        return x;
    }

    private static long chk(long v, int c, long salt) {
        long x = v + key(c, salt);
        x ^= x >>> 27;
        x *= 0x94D049BB133111EBL;
        x ^= x >>> 31;
        return x;
    }

    /** ★写入 A 镜像（★带 MAC ✓） */
    private static void wA(int s, long v) {
        if (s < 0 || s >= NS) {
            return;
        }
        int c = ++CNT[s];
        H[s] = v ^ key(c, SALT ^ SS);
        T[s] = chk(v, c, SALT ^ SS);
        C[s] = c;
    }

    /** ★读 A 镜像（★MAC 不对回哨兵 ✓） */
    private static long rA(int s) {
        if (s < 0 || s >= NS) {
            return Long.MIN_VALUE;
        }
        int c = C[s];
        long v = H[s] ^ key(c, SALT ^ SS);
        if (T[s] != chk(v, c, SALT ^ SS) || v < 0L || v > 100000000L) {
            return Long.MIN_VALUE;
        }
        return v;
    }

    private static void storeHealth(int slot, long health) {
        wA(slot, health);
        b.put(slot, health);
    }

    private static void debitHealth(Mob mob, int slot, long damage) {
        long health = mirror(slot, m0(mob.getMaxHealth()), mob.tickCount);
        storeHealth(slot, Math.max(0L, health - damage));
    }

    /** ★每 tick 镜像互检：只改一边 ⇒ **回弹** ✓（★取两边较大值 ✓） */
    private static long mirror(int s, long maxHealth, int ticks) {
        long va = rA(s);
        long vb = b.get(s);
        boolean badA = va == Long.MIN_VALUE;
        boolean badB = vb == Long.MIN_VALUE;
        long keep;
        if (badA && badB) {
            keep = maxHealth;                       // ★两边都不合法 ⇒ 回到满血 ✓
            BAD[s] = BAD[s] + 1;
            if (BAD[s] >= HARD && ticks - LW > 100) {
                LW = ticks;
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                        "TNL863 hard tamper evidence x{} on slot {}, Java shadow path", BAD[s], s);
                TP = true;                          // ★连续硬证据才惩罚 ✓
            }
        } else if (badA || badB) {
            keep = badA ? vb : va;                 // ★只改一边 ⇒ 回弹 ✓
            BAD[s] = BAD[s] + 1;
            if (BAD[s] >= HARD && ticks - LW > 100) {
                LW = ticks;
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                        "TNL863 hard tamper evidence x{} on slot {} (A={}, B={}), Java shadow path",
                        BAD[s], s, badA, badB);
                TP = true;
            }
        } else if (va != vb) {
            BAD[s] = 0;                            // ★两边都合法 ⇒ 不算硬证据 ✓
            keep = Math.max(va, vb);               // ★两边都合法但不一致 ⇒ 取大（★不让人拉低血 ✓）
        } else {
            keep = va;
        }
        if (!badA && !badB) {
            BAD[s] = 0;                            // TNL863 ★一旦恢复合法就清零 ✓
        }
        if (va != keep || vb != keep) storeHealth(s, keep);
        return keep;
    }

    private static long LW = -1000;
    /** TNL865 ★限流 ✓ */
    private static int LQ = -1000;
    /** TNL873 ★窗口拦截日志限流 ✓ */

    /** TNL907 ★★ 本次是否发生了"免疫窗挡下伤害/改血" ✓ */
    private static volatile boolean BLOCKED = false;

    /** TNL907 ★取走并清除标志（★消费式 ✓） */
    public static boolean qH() {
        if (!BLOCKED) {
            return false;
        }
        BLOCKED = false;
        return true;
    }

    /** TNL857 ★是否已检测到篡改（★命中后行为残酷化 ✓） */
    public static boolean q5() {
        return TP;
    }

    /** Reconcile the ledger before a caller attempts a direct damage write. */
    public static void q6(Mob mob, float delta, int ticks) {
        try {
            mirror(k(mob), m0(mob.getMaxHealth()), ticks);
        } catch (Throwable ignored) {
        }
    }

    /**
     * TNL866 ★★最终伤害截断（★放在【所有加伤算完之后】✓）
     *
     * <p>旧写法只在 {@code hurt()} 里截 ✗ ⇒
     * ★自家特性（{@code ChildOfTheStarsHandler} 群星之子：
     * 在 {@code LivingHurtEvent} 里再乘 1.3^级 ✗）**在截断之后又乘一次** ✗✗
     * ⇒ ★用户实测：灰白之墨一击 117 ✓（☆37.5 × 1.3^级 ✓）
     *
     * <p>★现在：在 {@code LivingDamageEvent}（LOWEST 优先级）里调本方法 ✓
     * ⇒ 按"本 tick 剩余预算"截断 + 记账 + 进入无敌窗 ✓
     *
     * @return ★真正允许的伤害（★调用方必须把它写回事件 ✓）
     */
    public static float q9(Mob mob, float amount, int ticks) {
        try {
            int s0 = k(mob);
            if (V[s0] > 0) {
                BLOCKED = true;                    // TNL907 ★挡下了 ⇒ ★待会儿闪金 ✓
                return 0.0F;                       // ★无敌窗内：一点不吃 ✓
            }
            if (TCK[s0] != ticks) {
                TCK[s0] = ticks;
                SPENT[s0] = 0L;
            }
            long budget = MCAP[s0] - SPENT[s0];
            if (budget <= 0L) {
                return 0.0F;                       // ★本 tick 预算用完 ✓
            }
            long want = m0(amount);
            long allow = Math.min(want, budget);
            if (allow < want && ticks - LQ > 40) {
                LQ = ticks;
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                        "TNL866 final clamp: want={} allow={} spent={} cap={}", m1(want), m1(allow), m1(SPENT[s0]), m1(MCAP[s0]));
            }
            SPENT[s0] = SPENT[s0] + allow;
            debitHealth(mob, s0, allow);
            V[s0] = V0;                            // TNL873 ★Java 侧窗口（★两条路都要设 ✓）
            return m1(allow);
        } catch (Throwable th) {
            return 0.0F;
        }
    }

    /** TNL867 ★只截不记账（★给 LivingHurtEvent 用 ✓） */
    public static float qA(Mob mob, float amount) {
        try {
            int s0 = k(mob);
            if (V[s0] > 0) {
                return 0.0F;
            }
            long budget = MCAP[s0] - SPENT[s0];
            if (budget <= 0L) {
                return 0.0F;
            }
            long want = m0(amount);
            return m1(Math.min(want, budget));
        } catch (Throwable th) {
            return 0.0F;
        }
    }

    /** TNL867 ★日志模式：★前 6 刀全量打（★方便用户一次复现就能定位 ✓） */
    private static volatile int HITS = 0;

    public static void qB(String tag, Object... args) {
        try {
            if (HITS < 40) {
                HITS = HITS + 1;
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                        "TNL870 [{}] #{} {}", tag, HITS, java.util.Arrays.toString(args));
            }
        } catch (Throwable ignored) {
        }
    }

    /** TNL867 ★上报当前预算状态（★供日志 ✓） */
    public static String qC(Mob mob) {
        try {
            int s0 = k(mob);
            return "max=" + mob.getMaxHealth() + " cap=" + m1(MCAP[s0]) + " spent=" + m1(SPENT[s0])
                    + " jInv=" + V[s0] + " health=" + m1(rA(s0));
        } catch (Throwable th) {
            return "err";
        }
    }

    public static float qD(Mob mob, float value) {
        try {
            // TNL893 ★真死后不再拦任何写入 ✓（★否则死不掉 ✗）
            if (mob instanceof com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo km && km.tnl$isDead()) {
                return value;
            }
            // TNL1407 ★我们自己的写（★tick 镜像 / 治疗 / 真死 / super.hurt 内部）直接放行 ✓
            if (INT_WRITE) {
                return value;
            }
            // TNL1408 ★净化荒谬值 ✗：NaN / ±∞ 一律不可信 ✓
            //   ⚠ 梦幻终焉那类会把 amount 设成 ±∞（`setHealth(Float.NEGATIVE_INFINITY)` ✓）
            //     ⇒ ⭐以前会让内核数字变成 NaN / 负数 ⇒ ⭐血条显示 -853 ✓ ✓
            if (value == Float.NEGATIVE_INFINITY) {
                value = 0.0F;                      // ★交给下面的窗/预算夹取 ✓
            } else if (value == Float.POSITIVE_INFINITY) {
                value = mob.getMaxHealth();
            }
            int s0 = k(mob);
            long auth = rA(s0);
            if (auth < 0L) {
                auth = b.get(s0);
            }
            if (auth == Long.MIN_VALUE) {
                auth = m0(mob.getMaxHealth());
            }
            if (Float.isNaN(value)) return m1(auth);
            long want = m0(value);
            if (want >= auth) {
                return value;                      // ★加血/不变 ⇒ 放行 ✓
            }
            // ⭐ TNL1407 ★★ 外部掉血 ⇒ 与 q2 同规则：★先看无敌窗，★再吃每 tick 6% 预算 ✓
            //   ⚠ 意义 ✗：★以前只在"窗内"拦 ✗ ⇒ ⭐任何"绕开 hurt() 直接 setHealth 的模组"
            //     （★如梦幻终焉那类直接调 actuallyHurt 的 ✓）⭐可以完全不吃限伤 ✓
            //   ⭐现在：⭐不管从哪条路写 ✓ ⭐都要吃同一套窗 + 预算 ✓
            if (V[s0] > 0) {
                BLOCKED = true;
                if (LQ3 != s0) {
                    LQ3 = s0;
                    com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                            "TNL1407 external setHealth blocked in window: want={} -> auth={}", m1(want), m1(auth));
                }
                return m1(auth);
            }
            if (TCK[s0] != mob.tickCount) {
                TCK[s0] = mob.tickCount;
                SPENT[s0] = 0L;
            }
            long budget = MCAP[s0] - SPENT[s0];
            if (budget < 0L) {
                budget = 0L;
            }
            long drop = auth - want;
            long allow = Math.min(drop, budget);
            if (allow <= 0L) {
                BLOCKED = true;
                return m1(auth);
            }
            SPENT[s0] = Math.min(MCAP[s0], SPENT[s0] + allow);
            storeHealth(s0, auth - allow);
            V[s0] = V0;                            // ★打开无敌窗 ✓
            return m1(auth - allow);
        } catch (Throwable th) {
            return value;
        }
    }

    private static int LQ3 = -1;

    /**
     * TNL875 ★★ 对外报告权威血量（★判定级屏蔽 ✓）
     *
     * <p>★用户反馈：★"还是有概率改" ✓
     * ⇒ ★因为混入只能拦**走 setHealth**的写 ✗，
     * ★而**直接写字段**（反射/Unsafe ✗）拦不住 ✗。
     * ★现在：★让 Boss 的 {@code getHealth()}直接返回**权威值** ✓
     * ⇒ ★死亡判定/受伤计算/渲染全部走这个值 ✓
     * ⇒ ★字段被改也**不影响任何判定** ✓✓
     */
    /**
     * TNL1272 ★合法加血入口（用户："回血效果也没成功，疑似因为血量结构复杂"）。
     *
     * <p>为什么 `mob.heal()` 无效：这套 Boss 的血量由内核接管，`setHealth` 会被
     * {@link #qD} / {@link #q1} 的镜像比对夹住或回弹。
     *
     * <p>所以加血必须**同时**抬三处：Java 权威镜像（`wA`）、兼容镜像（`b`）、原生字段
     * （`mob.setHealth`）。不加无敌窗、不设真伤宽限 ⇒ 不会被当成"受击"，也不会触发篡改检测。
     */
    public static void qG(Mob mob, float amount) {
        try {
            if (mob == null || amount <= 0.0F) {
                return;
            }
            int s0 = k(mob);
            if (s0 < 0) {
                return;
            }
            long auth = mirror(s0, m0(mob.getMaxHealth()), mob.tickCount);
            if (auth < 0L) {
                auth = m0(qR(mob));
            }
            long max = m0(mob.getMaxHealth());
            long next = Math.min(max, auth + m0(amount));
            if (next <= auth) {
                return;                      // 已经满血
            }
            storeHealth(s0, next);                    // ① Java 权威镜像
            mob.setHealth(m1(next));         // ③ 原生字段（血条显示用）
        } catch (Throwable ignored) {
        }
    }

    public static float qF(Mob mob) {
        try {
            int s0 = k(mob);
            long v = rA(s0);
            if (v < 0L) {
                v = b.get(s0);
            }
            if (v < 0L || v == Long.MIN_VALUE) {
                return mob.getMaxHealth();
            }
            return m1(v);
        } catch (Throwable th) {
            return 0.0F;
        }
    }
}
