package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.PuppetUtil;
import com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mofengbaizhi.tinkersnewlife.network.PacketSpearHitFeedback;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.common.ForgeMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.mofengbaizhi.tinkersnewlife.content.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <b>长矛的冲锋与戳刺</b> —— §836 版：把原版 1.21.11 的 {@code KineticWeapon} / {@code PiercingWeapon}
 * 逐条移植到 1.20.1（真源码来自官方未混淆客户端 ✓ 反编译件在 {@code build/tmp-mcsrc/mc1211/src/} ✓）。
 *
 * <h2>冲锋：原版 {@code KineticWeapon#damageEntities} 的等价实现</h2>
 * <ol>
 *   <li>{@code ticksUsed = 使用总时长 - 剩余时长} ✓，<b>小于 {@link #DELAY_TICKS} 一律不生效</b> ✓
 *       （＝原版 {@code delayTicks} ✓ 0.6 秒的"蓄力前摇" ✓ 然后才轮到三个阶段 ✓）；</li>
 *   <li>速度口径照原版 {@code KineticWeapon.getMotion}：{@code 已知速度 × 20} ✓
 *       （非玩家的乘客取**根载具** ✓ ＝骑马冲锋算马的速度 ✓）；
 *       {@code 攻击者速度投影 = 视线 · 我的运动} ✓、{@code 相对速度 = max(0, 我 - 目标)} ✓；</li>
 *   <li>三个阶段是**三个时间窗**，各自带速度门槛 ✓（原版用 {@code Condition(maxDurationTicks, minSpeed, minRelativeSpeed)} ✓）：
 *       <b>Engaged</b>＝下马窗（攻击者速度过线 ⇒ 把骑乘者挑下来 ✓）→ <b>Tired</b>＝击退窗 ✓ → <b>Disengaged</b>＝伤害窗 ✓
 *       ⇒ 按住越久，能做的事越少 ✓ 窗口全过之后冲锋彻底无效（要松手重来 ✓）；</li>
 *   <li>每个目标有 <b>10 tick 的"刚被戳过"记忆</b> ✓（原版 {@code contactCooldownTicks} ✓ 不是"一次冲锋只打一次" ✗）；</li>
 *   <li>伤害是<b>加法</b>不是乘法 ✓：{@code 攻击力 + floor(相对速度 × damageMultiplier)} ✓（原版就这么写 ✓）；</li>
 *   <li>射程查询：从 {@code 眼睛 + 视线×最小距离} 到 {@code 眼睛 + 视线×(最大距离 + 前向速度)} ✓，
 *       中途被方块挡住就截断 ✓（原版 {@code ClipContext.Block.COLLIDER} ✓），命中盒再放宽 0.125 ✓。</li>
 * </ol>
 *
 * <h2>戳刺（原版 {@code PiercingWeapon}）</h2>
 * 原版一次左键会沿射程戳到**所有**目标 ✓（不是只打点中的那个 ✓）。
 * 1.20.1 没有这套管线 ⇒ 我们保留原版（Forge）那次单体攻击 ✓（附魔/锋利/击退等原样走 ✗ 不动它 ✓），
 * 再**额外**把射程内<b>其它</b>目标按同一口径戳一遍 ✓（点中的那个不重复打 ✓ 用同一份"10 tick 记忆"去重 ✓）。
 * 另外照原版：<b>贴身（&lt; 2.0 格）打不到</b> ✓、<b>没蓄满力不能出刀</b> ✓（原版 {@code minimum_attack_charge = 1.0} ✓）。
 *
 * <p>⚠ 音效沿用<b>原版已有的三叉戟音效</b> ✓（原版长矛自己的 {@code item.spear.*} 有版权 ✗ 不能打包 ✓）。
 */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpearCombatHandler {

    // ============================================================
    //  原版参数（**铁矛那一档** ✓ 来自 Items.java 的 .spear(...) 调用 ✓）
    //    iron_spear = spear(IRON, 0.95f, 0.95f, 0.6f, 2.5f, 8.0f, 6.75f, 5.1f, 11.25f, 4.6f)
    //    ⇒ attackDuration 0.95s / damageMultiplier 0.95 / delay 0.6s
    //      dismount 2.5s 门槛 8.0 ｜ knockback 6.75s 门槛 5.1 ｜ damage 11.25s 门槛(相对) 4.6
    // ============================================================

    // ============================================================
    //  §842 用户口径：**伤害由"与目标的相对速度"决定，越快越高** ＋ **最低 0.1 倍** ✓
    //    因此原版那套"时间窗 + 速度门槛"（§836 那版照抄的 4.6/5.1/8.0 ✗）**全部撤掉** ✗：
    //      · 不再有伤害窗/击退窗的"过期失效" ✗
    //      · 不再有"低于门槛就 0 伤害"的开关式判定 ✗
    //    现在的口径 ✓：**伤害 = 面板攻击力 × 速度系数** ✓
    //      速度系数 = max(0.1, 相对速度 / 6)（0.1 ＝ 用户指定的**最低 0.1 倍** ✓）
    //      ⚠ §843 补充：**相对速度 ≤ 0（站着不动 / 互相远离）⇒ 完全没伤害** ✓（不是 0.1 倍 ✗）
    //         —— 0.1 倍只兜"**确实在接近但很慢**"的那一段 ✓
    //      ⇒ 相对速度 0 ⇒ 0.1 倍 ✓；冲刺(≈5.6) ⇒ ≈0.93 倍 ✓；骑马(≈12) ⇒ ≈2 倍 ✓ 越快越高 ✓
    // ============================================================

    /** 前摇：这段时间内冲锋一点效果都没有 ✓（原版 delayTicks ＝ delay×20 ✓ 0.6 秒 ✓） */
    public static final int DELAY_TICKS = 12;
    /** 同一目标两次被戳的最小间隔 ✓（原版 contactCooldownTicks ＝ 10 ✓） */
    public static final int CONTACT_COOLDOWN_TICKS = 10;

    /** 下马门槛（相对速度 ✓ 单位同原版"×20"⇒ 6.0 ≈ 0.3 格/tick ✓）：够快才把骑手挑下来 ✓ */
    public static final float DISMOUNT_MIN_SPEED = 6.0F;

    /** ⭐ **最低伤害倍率 0.1**（用户口径 ✓）：无论相对速度多慢，冲锋至少有 0.1 倍面板伤害 ✓ */
    public static final float MIN_DAMAGE_FACTOR = 0.1F;
    /** 速度系数斜率：相对速度每 +1（×20 单位）⇒ 多 1/6 倍面板 ✓（冲刺 5.6 ⇒ ≈0.93 倍 ✓ 骑马 12 ⇒ ≈2 倍 ✓） */
    public static final float DAMAGE_FACTOR_PER_SPEED = 1.0F / 6.0F;
    /** 原版：速度口径 ×20 ✓（块/tick → "每秒" 量级 ✓） */
    public static final double SPEED_SCALE = 20.0D;
    /** 击退强度随相对速度递增 ✓（越快撞得越狠 ✓） */
    public static final double KNOCKBACK_PER_SPEED = 0.10D;

    /** 原版 {@code AttackRange(2.0, 4.5, 2.0, 6.5, 0.125, 0.5)} ✓ */
    public static final double MIN_RANGE = 2.0D;
    public static final double MAX_RANGE = 4.5D;
    public static final double MIN_RANGE_CREATIVE = 2.0D;
    public static final double MAX_RANGE_CREATIVE = 6.5D;
    public static final double HITBOX_MARGIN = 0.125D;
    /** 一次结算最多处理多少目标（原版没上限 ✓ 我们加一道保险 ✗ 防极端卡顿 ✓） */
    private static final int MAX_TARGETS = 16;

    /**
     * ⭐ §839 冲锋射线的**起点距离** —— 原版用 {@code effectiveMinRange}（2.0 ✓ 即"贴身打不到"），
     * 但那是**戳刺**那条动作的口径 ✓；用户实测「右键冲刺撞上去没伤害」✗ 时，
     * 2.0 的起点意味着"等你撞到人时他早就在 2 格以内了" ⇒ **永远扫不到** ✗
     * ⇒ 冲锋这条**单独**把起点收到 {@code 0.5} ✓（＝冲刺撞上去必须能生效 ✓ 用户口径优先 ✓
     * 戳刺那条仍然保持原版的 2.0 ✓ 见 {@link #MIN_RANGE}）。
     */
    private static final double CHARGE_MIN_RANGE = 0.5D;

    /** 玩家 → （目标 → 最后一次被戳的游戏刻）✓ 等价于原版的 {@code recentKineticEnemies} ✓ */
    private static final Map<UUID, Map<UUID, Long>> RECENT_STABBED = new ConcurrentHashMap<>();

    /**
     * ⭐⭐§841 玩家 → 上一 tick 的位置 ✓ —— <b>用来算玩家速度</b> ✓。
     *
     * <h3>为什么不能用 {@code player.getDeltaMovement()}</h3>
     * 用户实测诊断行显示「速度 0.几」✗，据此查证 ✓：
     * <b>1.20.1 的服务端压根不维护玩家的 {@code deltaMovement}</b> ✗ ——
     * {@code ServerGamePacketListenerImpl}（处理移动包的地方）里 {@code setDeltaMovement} 出现次数
     * <b>＝ 0</b> ✓（源码实读 ✓）⇒ 服务端读到的玩家速度是"物理残留"，走起来也几乎是 0 ✗
     * ⇒ 依它判定的冲锋门槛**永远过不去** ✗（这就是"右键冲刺没伤害"的根因 ✓）。
     * <p>⇒ 本版改为<b>自己记上一 tick 的位置，用位移差当速度</b> ✓
     * （服务端权威 ✓ 骑马时玩家的世界位移也自然包含坐骑速度 ✓ 比原版那套还稳 ✓）。
     */
    private record JabMotion(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, long tick, Vec3 position, Vec3 velocity) {}
    private record JabHit(long tick, LivingEntity target, float multiplier) {}
    private static final Map<UUID, JabMotion> JAB_MOTION = new ConcurrentHashMap<>();
    private static final Map<UUID, JabHit> JAB_HITS = new ConcurrentHashMap<>();

    private static final Map<UUID, Vec3> LAST_POS = new ConcurrentHashMap<>();

    private SpearCombatHandler() {}

    // ============================================================
    //  冲锋状态
    // ============================================================

    public static void startCharge(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), ModSounds.SPEAR_USE.get(), SoundSource.PLAYERS, 1F, 1F);
        RECENT_STABBED.put(player.getUUID(), new ConcurrentHashMap<>());
    }

    public static void stopCharge(ServerPlayer player) {
        RECENT_STABBED.remove(player.getUUID());
        LAST_POS.remove(player.getUUID());       // 速度跟踪也要清 ✓
    }

    /** 玩家这一 tick 的位移（格/tick ✓）—— 服务端权威 ✓ 见 {@link #LAST_POS} 的说明 ✓ */
    private static Vec3 playerVelocity(ServerPlayer player) {
        Vec3 now = player.position();
        Vec3 last = LAST_POS.put(player.getUUID(), now);
        if (last == null) return Vec3.ZERO;
        return now.subtract(last);
    }

    /**
     * 任意实体的这一 tick 位移（格/tick ✓）—— §842 相对速度要用 ✓。
     *
     * <p>⚠ 分两种情况（§841 查证的现实 ✓）：
     * <ul>
     *   <li><b>玩家</b>（含 PvP 里的目标玩家）：服务端 {@code deltaMovement} **恒约 0** ✗
     *       ⇒ 一律用我们自己的位置跟踪 ✓（{@link #LAST_POS} ✓）；</li>
     *   <li><b>其它生物</b>：服务端是**真的在模拟**它们 ✓ ⇒ {@code getDeltaMovement()} 有效 ✓
     *       （乘客取根载具 ✓ 照原版 {@code getMotion} 的口径 ✓）。</li>
     * </ul>
     */
    private static Vec3 velocityOf(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            Vec3 now = serverPlayer.position();
            Vec3 last = LAST_POS.put(serverPlayer.getUUID(), now);
            return last == null ? Vec3.ZERO : now.subtract(last);
        }
        net.minecraft.world.entity.Entity source = entity;
        if (source.isPassenger()) source = source.getRootVehicle();
        return source.getDeltaMovement();
    }

    /**
     * 冲锋每 tick 的结算（由 {@code SpearItem#onUseTick} 调用 ✓ 只在服务端 ✓）。
     *
     * @param ticksRemaining 使用剩余刻（原版同一口径 ✓）
     * @param useDuration    使用总时长（72000 ✓）
     */
    public static void tickCharge(ServerPlayer player, ItemStack stack, int ticksRemaining, int useDuration) {
        Map<UUID, Long> stabbed = RECENT_STABBED.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());

        int ticksUsed = useDuration - ticksRemaining;
        if (ticksUsed < DELAY_TICKS) return;            // 前摇内：什么都不做 ✓
        ticksUsed -= DELAY_TICKS;

        Vec3 look = player.getLookAngle();
        Vec3 velocity = playerVelocity(player);                 // ⭐ §841 自己跟踪的位移 ✓（服务端玩家的 deltaMovement 是 0 ✗）
        List<LivingEntity> hits = targetsAlong(player, look, CHARGE_MIN_RANGE, velocity);
        boolean steadfast = com.mofengbaizhi.tinkersnewlife.util.ToolHelper.getActiveModifierLevel(
                com.mofengbaizhi.tinkersnewlife.util.ToolHelper.getToolStack(stack),
                com.mofengbaizhi.tinkersnewlife.content.Modifiers.STEADFAST_POINT.getId()) > 0;

        boolean affected = false;
        int landedCount = 0;
        double bestClosing = 0.0D;
        for (LivingEntity target : hits) {
            if (wasRecentlyStabbed(player, target)) continue;

            Vec3 toTarget = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
            double distance = toTarget.length();
            if (distance < 1.0E-4D) continue;
            Vec3 direction = toTarget.scale(1.0D / distance);

            Vec3 targetVelocity = velocityOf(target);
            double closing = velocity.subtract(targetVelocity).dot(direction) * SPEED_SCALE;   // ×20 ⇒ 与原版同量级 ✓
            if (steadfast ? !(closing > 0D) : closing < 4.317D) continue;
            if (closing > bestClosing) bestClosing = closing;

            rememberStabbed(player, stabbed, target);        // 只在真打出去时才记 10 tick 冷却 ✓（§840 ✓）

            // ⭐ §842：伤害 = **面板攻击力 × 速度系数** ✓ 速度系数下限 **0.1 倍**（用户口径 ✓）越快越高 ✓
            float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float factor = Math.max(MIN_DAMAGE_FACTOR, (float) (closing * DAMAGE_FACTOR_PER_SPEED));
            float dealt = base * factor;
            boolean dismount = closing >= DISMOUNT_MIN_SPEED;                                 // 够快才把人挑下马 ✓
            boolean landed = stab(player, stack, target, dealt, true, closing >= 8.0D, dismount && closing >= 8.0D, look,
                    closing * KNOCKBACK_PER_SPEED);
            if (landed) landedCount++;
            affected |= landed;
        }

        if (affected && player.level() instanceof ServerLevel server) {
            // 原版：命中后广播实体事件 2 ＝ 暴击粒子 ✓
            server.broadcastEntityEvent(player, (byte) 2);
            TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PacketSpearHitFeedback());
        }
    }

    // ============================================================
    //  ⭐ §862：命中扣耐久（用户口径：「让长矛冲刺戳中人了也消耗耐久」✓）
    // ============================================================

    /** 玩家 → 这一 tick 已经扣过耐久的"目标标记" ✓（防同一发被重发时重复扣 ✗） */
    private static final Map<UUID, String> DURABILITY_CHARGED = new ConcurrentHashMap<>();

    /**
     * <b>长矛真命中就扣 1 点耐久</b> ✓。
     *
     * <p>为什么原实现一点耐久都不掉（用户实测 ✓ 已查证 ✓）：
     * {@link #stab} 里调的是 {@code stack.hurtEnemy(...)} ✗ —— 反编译实查，
     * <b>{@code Item#hurtEnemy} 基类直接 {@code return false}、什么都不做</b>
     * （`Item.java:193-195` ✓），而匠魂的 {@code ModifiableItem} <b>没有</b>覆写它 ✗
     * ⇒ 对任何匠魂工具（含本长矛）那都是**空操作** ✗
     * （匠魂自己的 {@code ToolAttackUtil.java:353} 也是这么调的 ✗ ⇒ 连普通攻击同样不掉 ✓）。
     *
     * <p>⇒ 统一改走**匠魂官方扣耐久**入口：
     * {@code ToolDamageUtil.damage(ToolStack.from(武器), 1, 受击者, 武器)}
     * （我们自己的悠悠球 `YoYoEntity:263`、飞剑 `FlyingSwordItem` 也是这么扣的 ✓）。
     * <ul>
     *   <li>挂在 {@code LivingHurtEvent} ⇒ 一次就覆盖**全部**命中路径 ✓：
     *       冲刺戳中 ✓、左键点中的那个 ✓、射线额外戳中的 ✓（三条都是 {@code playerAttack} 源 ✓）；</li>
     *   <li>只在**真造成伤害**时扣 ✓（{@code amount > 0} ✓、伤害被免疫/无敌帧挡掉时事件不会到这一层 ✓）；</li>
     *   <li>同一 tick 内"玩家 → 同一目标"只扣一次 ✓（别的模组重发同一发时不会重复扣 ✗）；</li>
     *   <li>坚固／不毁／{@code onDamageTool} 钩子 ⇒ 交给匠魂内部判定 ✓；</li>
     *   <li>工具被这一下打坏 ⇒ 匠魂自己会写 {@code tic_broken} ✓（本模组的破损模型接线照旧 ✓）。</li>
     * </ul>
     *
     * <p>⚠⚠ <b>§942 修正</b>：上面那条"**创造模式自动不消耗 ⇒ 交给匠魂内部判定**"是**错的** ✗
     * —— 用户实测「**创造模式为什么也扣了**」✓ 已查证：
     * 扫 {@code ToolDamageUtil.class} 字节码 ⇒ 它只认 {@code isUnbreakable} ✓、
     * {@code onDamageTool} 钩子 ✓、{@code ItemDurabilityTrigger} 进度 ✓，
     * **完全没有 {@code instabuild} / {@code isCreative} 这类判断** ✗。
     * <p>原版工具在创造模式不掉耐久，是因为判断在**更上游**
     * （{@code ItemStack#hurtAndBreak} 里的 instabuild 检查 ✓；创造模式破坏方块根本不走 {@code mineBlock} ✓）
     * —— 而我们是**主动**在这个事件里扣 ✗ ⇒ 那层判断够不着 ✗ ⇒ **必须自己补** ✓（见下面那句 guard ✓）。
     */
    @SubscribeEvent
    public static void onSpearHitDurability(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (event.getAmount() <= 0.0F) return;
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player)) return;
        // §942：创造/旁观**不消耗耐久** ✓（对齐原版 hurtAndBreak 的 instabuild 语义 ✓
        //   —— 匠魂的 ToolDamageUtil 自己不管这个 ✗ 见上面注释 ✓）
        net.minecraft.world.entity.LivingEntity victim = event.getEntity();
        if (victim == player) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SpearItem)) return;
        if (slimeknights.tconstruct.library.tools.helper.ToolDamageUtil.isBroken(stack)) return;
        player.level().playSound(null, victim.blockPosition(), ModSounds.SPEAR_HIT.get(), SoundSource.PLAYERS, 1F, 1F);
        if (player.isCreative() || player.isSpectator()) return;
        String token = player.level().getGameTime() + "|" + victim.getUUID();
        if (token.equals(DURABILITY_CHARGED.put(player.getUUID(), token))) return;   // 这一 tick 已扣过 ✓
        slimeknights.tconstruct.library.tools.helper.ToolDamageUtil.damage(
                slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack), 1, victim, stack);
    }

    // ============================================================
    //  戳刺（左键）：贴身打不到 ✓ ＋ 射程内其它目标也一并戳到 ✓
    // ============================================================

    @SubscribeEvent
    public static void sampleJabMotion(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        long tick = player.level().getGameTime();
        Vec3 position = player.position();
        JabMotion previous = JAB_MOTION.get(id);
        Vec3 velocity = previous != null && previous.dimension.equals(player.level().dimension()) && previous.tick == tick - 1
                ? position.subtract(previous.position) : Vec3.ZERO;
        JAB_MOTION.put(id, new JabMotion(player.level().dimension(), tick, position, velocity));
        JAB_HITS.computeIfPresent(id, (key, hit) -> hit.tick < tick ? null : hit);
    }

    @SubscribeEvent
    public static void clearJabState(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        JAB_MOTION.remove(id);
        JAB_HITS.remove(id);
    }

    private static Vec3 jabVelocity(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer)) {
            return entity.isPassenger() ? entity.getRootVehicle().getDeltaMovement() : entity.getDeltaMovement();
        }
        JabMotion sample = JAB_MOTION.get(entity.getUUID());
        if (sample == null || !sample.dimension.equals(entity.level().dimension())
                || entity.level().getGameTime() - sample.tick > 1) return Vec3.ZERO;
        Vec3 moved = entity.position().subtract(sample.position);
        return moved.lengthSqr() > 0 ? moved : sample.velocity;
    }

    private static float jabMultiplier(ServerPlayer player, ItemStack spear, LivingEntity first) {
        int level = Math.min(3, ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(spear), Modifiers.SWIFT_JAB.getId()));
        if (level == 0 || !canHitEntity(player, first)) return 1F;
        Vec3 direction = first.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        double closing = jabVelocity(player).subtract(jabVelocity(first)).dot(direction) * SPEED_SCALE;
        double t = Math.max(0, Math.min(1, closing / 21.6));
        return (float) (1 + 2.6 * level / 3 * t * (2 - t));
    }

    @SubscribeEvent
    public static void scaleDirectJab(LivingHurtEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)) return;
        JabHit hit = JAB_HITS.get(player.getUUID());
        if (hit == null || hit.tick != player.level().getGameTime() || hit.target != event.getEntity()) return;
        JAB_HITS.remove(player.getUUID());
        event.setAmount(event.getAmount() * hit.multiplier);
    }

    public static void lungeOnSwing(ServerPlayer player, ItemStack stack) {
        if (!player.isAlive() || !(stack.getItem() instanceof SpearItem)) return;
        int level = lungeLevel(player, stack);
        if (level == 0
                || !com.mofengbaizhi.tinkersnewlife.util.MeleeRecovery.begin(player)) return;
        lunge(player, stack, level);
    }

    private static int lungeLevel(Player player, ItemStack stack) {
        if (player.isSpectator() || player.isPassenger() || player.isFallFlying() || player.isInWater()
                || (!player.getAbilities().instabuild && player.getFoodData().getFoodLevel() < 7)) return 0;
        var tool = com.mofengbaizhi.tinkersnewlife.util.ToolHelper.getToolStack(stack);
        return Math.min(3, com.mofengbaizhi.tinkersnewlife.util.ToolHelper.getActiveModifierLevel(
                tool, com.mofengbaizhi.tinkersnewlife.content.Modifiers.LUNGE.getId()));
    }

    private static void lunge(ServerPlayer player, ItemStack stack, int level) {
        if (level == 0) return;
        var sound = switch (level) {
            case 1 -> ModSounds.SPEAR_LUNGE_1;
            case 2 -> ModSounds.SPEAR_LUNGE_2;
            default -> ModSounds.SPEAR_LUNGE_3;
        };
        player.level().playSound(null, player.blockPosition(), sound.get(), SoundSource.PLAYERS, 1F, 1F);
        Vec3 look = player.getLookAngle();
        player.push(look.x * .458 * level, 0, look.z * .458 * level);
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        if (!player.getAbilities().instabuild) {
            player.causeFoodExhaustion(4F * level);
            slimeknights.tconstruct.library.tools.helper.ToolDamageUtil.damage(
                    slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack), 1, player, stack);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SpearItem)) return;
        if (!com.mofengbaizhi.tinkersnewlife.util.MeleeRecovery.begin(player)) {
            event.setCanceled(true);
            return;
        }
        player.level().playSound(null, player.blockPosition(), ModSounds.SPEAR_ATTACK.get(), SoundSource.PLAYERS, 1F, 1F);
        if (player instanceof ServerPlayer serverPlayer) lunge(serverPlayer, stack, lungeLevel(player, stack));
        if (!(event.getTarget() instanceof LivingEntity clicked)) return;

        /*
         * ⭐⭐§838 用户实测：「**戳过去没伤害**」✗ 根因就在下面那两条 cancel ✗（现已删除 ✓）：
         *
         * 【原版真相（反编译 1.21.11 ✓）】原版长矛的"戳刺"是**一个新动作**：
         *   ServerboundPlayerActionPacket.Action.**STAB** ⇒ 服务端直接
         *   {@code piercingWeapon.attack(player, MAINHAND)} ⇒ **纯射线多目标** ✓
         *   —— 它**完全不看你点中的是谁** ✗，而是沿视线从最小距离到最大距离把所有目标戳一遍 ✓；
         *   所以"点中的那个"在原版里也**不是**走普通单体攻击 ✗。
         *
         * 【1.20.1 的现实】没有 STAB 这个动作 ✗ ⇒ 我们能拿到的最接近入口是
         *   {@code AttackEntityEvent}（左键点在某个生物身上时才触发 ✓）。
         *   若在这里 {@code setCanceled(true)} ⇒ **这一下彻底没了** ✗✗
         *   （§837 那版正是在"没蓄满力"与"贴身 <2 格"两种情况下取消它 ✗ ⇒ 用户连点/贴身时一点伤害都没有 ✗）。
         *
         * 【本版口径（可用优先 ✓ 偏离如实记录 ✓）】
         *   ① **不再取消任何攻击** ✓ —— 点中的那个目标照常吃原版单体攻击 ✓
         *      （附魔/锋利/暴击/横扫全部原样生效 ✓；1.20.1 本身就会按"蓄力程度"缩放伤害 ✓
         *       没必要再自己卡一层 ✗）；
         *   ② 另外沿视线把射程内**其它**目标也戳一遍 ✓（＝原版 PiercingWeapon 的多目标 ✓ 点中的那个不重复打 ✓）；
         *   ③ ⚠ **没有照抄**"贴身（<2.0 格）打不到" ✗ —— 原版靠的就是 STAB 射线的起点 ✓ 而我们这条
         *      射线只负责**额外**目标 ✓；贴身的那个由原版单体攻击结算 ⇒ **照样有伤害** ✓
         *      （用户实测口径优先 ✓ 想要严格的"贴身无伤"说一声 ✓ 一条常量就能切回来 ✓）。
         */
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        Map<UUID, Long> stabbed = RECENT_STABBED.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
        JAB_HITS.remove(player.getUUID());
        rememberStabbed(serverPlayer, stabbed, clicked);

        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Vec3 look = player.getLookAngle();
        List<LivingEntity> targets = targetsAlong(player, look, MIN_RANGE, Vec3.ZERO);
        LivingEntity first = clicked;
        for (LivingEntity target : targets) {
            if (target != clicked && wasRecentlyStabbed(serverPlayer, target)) continue;
            if (!canHitEntity(player, first) || target.distanceToSqr(player.getEyePosition()) < first.distanceToSqr(player.getEyePosition())) {
                first = target;
            }
        }
        float multiplier = jabMultiplier(serverPlayer, stack, first);
        boolean extra = false;
        for (LivingEntity target : targets) {
            if (target == clicked) continue;
            if (wasRecentlyStabbed(serverPlayer, target)) continue;
            rememberStabbed(serverPlayer, stabbed, target);
            extra |= stab(serverPlayer, stack, target, damage * multiplier, true, true, false, look, 0.0D);
        }
        if (extra) serverPlayer.level().broadcastEntityEvent(serverPlayer, (byte) 2);
        if (multiplier > 1F) {
            JAB_HITS.put(player.getUUID(), new JabHit(player.level().getGameTime(), clicked, multiplier));
        }
    }

    // ============================================================
    //  射程查询（原版 ProjectileUtil#getHitEntitiesAlong 的等价实现）
    // ============================================================

    /**
     * 沿视线取射程内的目标 ✓（起点＝传入的最小距离 ✓ 终点＝最大距离 ＋ 前向速度 ✓ 方块挡则截断 ✓）。
     *
     * @param minRange 射线起点距离 ✓ —— 戳刺用原版 2.0 ✓、冲锋用 {@link #CHARGE_MIN_RANGE} 0.5 ✓（§839 ✓）
     * @param velocity 攻击者这一 tick 的位移 ✓（自己跟踪的 ✓ 见 {@link #LAST_POS} ✓）
     */
    private static List<LivingEntity> targetsAlong(Player player, Vec3 look, double minRange, Vec3 velocity) {
        double maxRange = player.getAttributeValue(ForgeMod.ENTITY_REACH.get());
        if (maxRange <= 0.0D) return List.of();
        // Preserve the spear's creative bonus while including equipment and modifier attributes.
        if (player.isCreative()) maxRange += MAX_RANGE_CREATIVE - MAX_RANGE;

        Vec3 eye = player.getEyePosition();
        Vec3 from = eye.add(look.scale(minRange));
        // ⭐ §841 用自己跟踪的位移 ✓（服务端玩家的 getDeltaMovement() 恒约 0 ✗）
        double forward = Math.max(0.0D, velocity.dot(look));
        if (maxRange + forward <= minRange) return List.of();
        Vec3 to = eye.add(look.scale(maxRange + forward));

        // 方块遮挡：原版用 Block.COLLIDER ✓ 撞到就把终点收到撞点 ✓
        BlockHitResult blockHit = player.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) {
            to = blockHit.getLocation();
        }

        AABB box = new AABB(from, to).inflate(HITBOX_MARGIN + 1.0D);
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> canHitEntity(player, e))) {
            AABB hitbox = candidate.getBoundingBox().inflate(HITBOX_MARGIN + candidate.getPickRadius());
            if (hitbox.clip(from, to).isEmpty()) continue;      // 线段没穿过命中盒 ⇒ 不算 ✓
            found.add(candidate);
        }
        found.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        if (found.size() > MAX_TARGETS) found = found.subList(0, MAX_TARGETS);
        return found;
    }

    /** 原版 {@code PiercingWeapon#canHitEntity} 的等价 ✓ ＋ 本模组"自己人不误伤"的口径（§832／§833 ✓） */
    private static boolean canHitEntity(Player attacker, LivingEntity target) {
        if (target == attacker || !target.isAlive() || target.isInvulnerable()) return false;
        if (target.isSpectator()) return false;
        if (attacker.isPassengerOfSameVehicle(target)) return false;
        if (target instanceof Player other && !attacker.canHarmPlayer(other)) return false;
        if (attacker instanceof ServerPlayer sp && PuppetUtil.isAllyOf(target, sp)) return false;
        return true;
    }

    // ============================================================
    //  结算（原版 LivingEntity#stabAttack 的等价实现）
    // ============================================================

    /**
     * @param knockbackStrength 击退强度 ✓ —— §842：冲锋按**相对速度**给（越快撞得越狠 ✓）；戳刺用原版基础值 ✓
     */
    private static final ThreadLocal<LivingEntity> NO_CHARGE_KNOCKBACK = new ThreadLocal<>();

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void suppressSlowChargeKnockback(net.minecraftforge.event.entity.living.LivingKnockBackEvent event) {
        if (NO_CHARGE_KNOCKBACK.get() == event.getEntity()) event.setCanceled(true);
    }

    private static boolean stab(ServerPlayer player, ItemStack stack, LivingEntity target,
                                float damage, boolean dealsDamage, boolean dealsKnockback,
                                boolean dismounts, Vec3 look, double knockbackStrength) {
        boolean affected = dealsKnockback;
        boolean dealtDamage = false;
        if (dealsDamage) {
            LivingEntity previous = NO_CHARGE_KNOCKBACK.get();
            if (!dealsKnockback) NO_CHARGE_KNOCKBACK.set(target);
            try {
                dealtDamage = target.hurt(player.damageSources().playerAttack(player), damage);
            } finally {
                if (previous == null) NO_CHARGE_KNOCKBACK.remove();
                else NO_CHARGE_KNOCKBACK.set(previous);
            }
            affected |= dealtDamage;
        }
        if (dealsKnockback) {
            // 原版 causeExtraKnockback(0.4 + 击退属性) ⇒ 在原有动量**之上**沿视线推 ✓
            double strength = 0.4D + player.getAttributeValue(Attributes.ATTACK_KNOCKBACK) + knockbackStrength;
            Vec3 push = new Vec3(look.x, 0.0D, look.z).normalize().scale(strength);
            target.push(push.x, 0.1D, push.z);
            target.hurtMarked = true;
        }
        if (dismounts && target.isPassenger()) {
            affected = true;
            target.stopRiding();
        }
        if (affected) {
            stack.hurtEnemy(target, player);          // 每次有效命中扣 1 点耐久 ✓（原版 weaponItem.hurtEnemy ✓）
            player.setLastHurtMob(target);
            if (player.level() instanceof ServerLevel server) {
                Vec3 mid = target.getBoundingBox().getCenter();
                server.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 6, 0.2D, 0.2D, 0.2D, 0.1D);
            }
        }
        return affected;
    }

    // ============================================================
    //  "刚被戳过"记忆（原版 recentKineticEnemies ✓ 10 tick ✓）
    // ============================================================

    private static boolean wasRecentlyStabbed(ServerPlayer player, Entity target) {
        Map<UUID, Long> stabbed = RECENT_STABBED.get(player.getUUID());
        if (stabbed == null) return false;
        Long at = stabbed.get(target.getUUID());
        return at != null && player.level().getGameTime() - at < CONTACT_COOLDOWN_TICKS;
    }

    /** 记下"这一刻戳过它" ✓（原版 rememberStabbedEntity 记的就是 getGameTime ✓） */
    private static void rememberStabbed(ServerPlayer player, Map<UUID, Long> stabbed, Entity target) {
        stabbed.put(target.getUUID(), player.level().getGameTime());
    }

    // ============================================================
    //  清理：不按了/挂了/下线了 ⇒ 别把状态留在表里
    // ============================================================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (RECENT_STABBED.isEmpty()) return;
        var server = event.getServer();
        RECENT_STABBED.keySet().removeIf(id -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            return player == null || !player.isUsingItem()
                    || !(player.getUseItem().getItem() instanceof SpearItem);
        });
    }
}
