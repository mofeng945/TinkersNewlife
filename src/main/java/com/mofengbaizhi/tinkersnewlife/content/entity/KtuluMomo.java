package com.mofengbaizhi.tinkersnewlife.content.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import com.mofengbaizhi.tinkersnewlife.content.entity.ktulu.a;
import com.mofengbaizhi.tinkersnewlife.content.entity.ktulu.c;
import com.mofengbaizhi.tinkersnewlife.content.entity.ktulu.MomoHealthBridge;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import com.mofengbaizhi.tinkersnewlife.content.skill.MomoNearestPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 克图露·墨默（Ktulu Momo）—— 星辰魔女·墨默·克图露 ✓
 *
 * <h2>★本次改动（★用户口径 ✓）</h2>
 * <ul>
 *   <li>★**不再继承商人墨默的 AI** ✗ ⇒ 直接继承 {@link Monster} ✓
 *       只留一套标准敌对 AI（★近战/漂浮/游荡/看人✓）；</li>
 *   <li>属性：★626 血 ✓ 20 护甲 ✓ 15 韧性 ✓ 13 攻击 ✓ 0.4 速度 ✓
 *       ★完全抗击退 ✓ ★免疫火焰 ✓；</li>
 *   <li>★**不会被动挂任何负面效果** ✓（★{@code addEffect} 里拒收非正面 ✓）；</li>
 *   <li>★**单次伤害上限 = 最大生命的 6%** ✓；</li>
 *   <li>★**每 tick 记录血量** ✓ 一旦发现超过限伤 ⇒ **回弹补回** ✓；</li>
 *   <li>★受伤后 **1.5 秒无敌**（★无下限同款的无敌窗口：{@code invulnerableTime = 30} ✓）。</li>
 * </ul>
 */
public class KtuluMomo extends Monster implements com.mofengbaizhi.tinkersnewlife.util.TruePierce.PierceAware,
        software.bernie.geckolib.core.animatable.GeoAnimatable {

    /** ★单次伤害上限：最大生命的 6% ✓ */
    private static final float DAMAGE_CAP_RATIO = 0.06F;
    /** ★受伤后无敌：1.5 秒 = 30 tick ✓ */
    private static final int INVULN_TICKS = 30;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.tinkersnewlife.ktulu_momo.bossbar"),
            BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.PROGRESS);

    /** ★上一 tick 的血量（★用来查是否突破限伤 ✓） */
    private float lastHealth = -1.0F;

    // ==================== TNL876 ★性能：热点路径缓存 ✓ ====================
    /** ★权威血量缓存（★避免 getHealth 每次都查 map/调 JNI ✓） */
    private float tnl$auth = -1.0F;
    /** TNL893 ★★ 真死标志：★一旦真死 ⇒ ★彻底停止护血/回弹/对外遮蔽 ✓
     *  ★用户反馈：★"如果这一击伤害使他死亡，他又回弹血量，
     *  会进入斜倒抽携阶段，虽然能被打死，但掉落物和死亡判定已经提前了" ✓
     *  ★原因 ✗：★原版在血量到 0 时**立刻走死亡流程**（★掉战利品/判定/倒地 ✓），
     *  ★而我的回弹又把它拉回 1 血 ✗ ⇒ ★复活成"倒地抽携" ✓。
     */
    private boolean tnl$dead = false;

    /** TNL893 ★是否已真死（★供内核/混入判断 ✓） */
    public boolean tnl$isDead() {
        return this.tnl$dead;
    }
    /** ★上次同步给血条的进度（★没变就不发包 ✓） */
    private float tnl$prog = -1.0F;

    /** ★供内核/混入更新缓存 ✓ */
    public void tnl$setAuth(float v) {
        this.tnl$auth = v;
    }

    public KtuluMomo(EntityType<? extends KtuluMomo> type, Level level) {
        super(type, level);
        this.xpReward = 500;
    }

    private final com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState tnl$combat =
            new com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState();

    public com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState tnl$combat() { return tnl$combat; }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        if (tnl$isMomoMinion(target)) return false;
        if (!level().isClientSide) entityData.set(MELEE_AT,level().getGameTime());
        boolean hit = super.doHurtTarget(target);
        if (hit && this.tnl$bossForm() && this.tnl$combat.phase() == 2) {
            this.tnl$heal(this.getMaxHealth() * 0.005F);
        }
        return hit;
    }

    private boolean tnl$tryCombatDodge(DamageSource source) {
        if (!this.tnl$combat.canDodge(this.tickCount) || this.tnl$combat.phase() < 2
                || this.tnl$isStunned() || this.tnl$isBusy()) return false;
        boolean projectile = source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile;
        if (this.tnl$combat.phase() == 2 && !projectile) return false;
        float chance = this.tnl$combat.phase() == 3
                ? com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState.FINAL_DODGE_CHANCE
                : com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState.PROJECTILE_DODGE_CHANCE;
        if (this.getRandom().nextFloat() >= chance) return false;
        double angle = this.getRandom().nextDouble() * Math.PI * 2;
        if (!this.randomTeleport(this.getX() + Math.cos(angle) * 3, this.getY(),
                this.getZ() + Math.sin(angle) * 3, true)) return false;
        this.tnl$combat.didDodge(this.tickCount);
        if (source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker
                && attacker.distanceTo(this) <= 5 && !tnl$isMomoMinion(attacker)) {
            attacker.knockback(1.5, this.getX() - attacker.getX(), this.getZ() - attacker.getZ());
            com.mofengbaizhi.tinkersnewlife.content.curse.StunHandler.apply(attacker,
                    com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatState.STAGGER_TICKS,
                    com.mofengbaizhi.tinkersnewlife.content.curse.StunHandler.Mode.FULL);
        }
        return true;
    }

    @Override public void onAddedToWorld() {
        super.onAddedToWorld();
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) MomoBossPresence.remember(serverLevel, this);
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> COMBAT_FACING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private int requestedFacing = -1;
    public void faceCombatDirection(net.minecraft.world.phys.Vec3 direction) {
        requestedFacing = com.mofengbaizhi.tinkersnewlife.content.skill.MomoFacing.pack(direction, yBodyRot);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 626.0D)
                .add(Attributes.ARMOR, 20.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 15.0D)
                .add(Attributes.ATTACK_DAMAGE, 13.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.4D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new com.mofengbaizhi.tinkersnewlife.content.skill.MomoFlightEntryGoal(this));
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // TNL1251 受击硬直：优先级 0（最高）并占 MOVE|LOOK ⇒ 会挤掉近战/游走，实现"站住 1 秒"
        this.goalSelector.addGoal(0, new com.mofengbaizhi.tinkersnewlife.content.skill.MomoHurtGoal(this));
        // TNL1261 换成只占 MOVE 的近战 Goal：配合技能禁用 LOOK 旗，
        // 施法期间它连起手都做不到 ⇒ 不再一边施法一边往玩家身上寻路。
        this.goalSelector.addGoal(1, new com.mofengbaizhi.tinkersnewlife.content.skill.MomoCombatGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        // TNL1174 技能现在都是 Goal，和诡厄使徒注册法术的方式一样
        // TNL1202 准则规定："开关"应该体现在注册处，而不是散落在
        // 技能内部：只注册打开的技能。方便一次单测一个技能。
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.BLINK) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.BlinkGoal(this));
        }
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.ASTRAL_RESONANCE) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.ResonanceGoal(this));
        }
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.DISCORDANT_CHORD) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.ChordGoal(this));
        }
        // TNL1253 生息绝响：血量 < 80% 时主动放一次（10 秒领域 / 120 秒冷却）
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.BREATH_REQUIEM) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.RequiemGoal(this));
        }
        // TNL1282 拉莱耶之影：血量 <= 50% 时自动召唤 3 个分身（无前摇、不可打断）
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.RLYEH_SHADOW) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.RlyehShadowGoal(this));
        }
        // TNL1287 飞踢：2 倍速度冲刺 → 斜向踢击 → 击飞 ＋ 撞墙钝伤
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.COMET_KICK) {
            this.goalSelector.addGoal(3, new com.mofengbaizhi.tinkersnewlife.content.skill.MomoKickGoal(this));
        }
        if (com.mofengbaizhi.tinkersnewlife.content.skill.MomoSkills.STAR_DREAM) {
            this.goalSelector.addGoal(0, new com.mofengbaizhi.tinkersnewlife.content.skill.StarDreamGoal(this));
        }
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(0, new MomoNearestPlayerGoal(this));
    }

    @Override
    public boolean fireImmune() {
        return true;   // ★免疫火焰 ✓
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    /** ★★ 不接受任何非正面效果 ✓（★被动挂不上 ✓） */
    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        try {
            if (effect != null && !effect.getEffect().isBeneficial()) {
                return false;
            }
        } catch (Throwable ignored) {
        }
        return super.addEffect(effect, source);
    }

    /**
     * TNL851 ★★ 伤害全部走内核判定 ✓（★限伤 6% + 无敌窗口 ✓）
     *
     * <p>★★ 这里**不读原版血量**做任何判断 ✗ ⇒
     * 逆向改 {@code getHealth()}/原版数据都**不影响**结算 ✓
     * （★原版那个值只是**显示镜像**，每 tick 被内核覆写 ✓）。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        // TNL1282 分身不是 Boss 本体：不吃血量内核（限伤/无敌窗/回弹都没有），走原版受伤
        if (!this.tnl$bossForm()) {
            return super.hurt(source, amount);
        }
        if (this.level().isClientSide || this.tnl$dead) {
            return super.hurt(source, amount);   // TNL893 ★真死后不干预 ✓
        }
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
            this.tnl$pendingLootPlayer = player;
            this.tnl$pendingLootPlayerTime = 100;
        }
        // Record aggression before the boss-specific dodge, shield and damage gates.
        MomoNearestPlayerGoal.retaliate(this, source, amount);
        a.q0(this);
        this.tnl$combat.tick(this);
        if (visualPhase() != tnl$combat.phase()) {
            entityData.set(DATA_PHASE_START, level().getGameTime());
            entityData.set(DATA_VISUAL_PHASE, tnl$combat.phase());
        }
        if (this.tnl$tryCombatDodge(source)) return false;
        // TNL1282 拉莱耶之影：**分身还活着 ⇒ 本体免疫**（用户口径："不击杀分身无法对墨默造成伤害"）
        if (this.tnl$shadowShieldActive()) {
            return false;
        }
        // TNL871 ★★ 真伤识别：★这些伤害类型不会通知 onTruePierce ✗
        //   ⇒ ★旧写法会把它当普通伤害放行（★实测 25.5 ✓）
        //   ★现在：★**按伤害类型直接拦** ✓ —— ★不掉血 ✗ ★不出伤害数字 ✗ ★不吃惩罚 ✗
        String tnl$id = source.getMsgId();
        if (tnl$id != null && (tnl$id.contains("truePierce") || tnl$id.contains("true_pierce"))) {
            // TNL872 ★★ 用户口径（★最终版 ✓）：
            //   ★真伤**照常打伤害** ✓ —— ★不再一律拦掉 ✗
            //   ★但必须**吃免疫窗的约束** ✓（★窗内打不动 ✗ ★也不能把窗清掉 ✗）
            //   ★所以这里**只记录不拦**✗ ⇒ ★下面走同一套闸门
            //   （q2：无敌窗内返回 0 ✓）+ 限伤（LivingHurt/LivingDamage LOWEST ✓）。
            a.qB("PIERCE", tnl$id, amount, a.qC(this));
        }
        // TNL866 ★★ hurt 只当"闸门"：无敌窗内/预算用完就直接拦 ✓
        //   ★真正的限伤在 LivingDamageEvent（LOWEST）里做 ✓（★因为伤害会在那之前被各特性放大 ✓）
        float gate = a.q2(this, amount, this.tickCount);
        a.qB("GATE", source.getMsgId(), amount, "gate=", gate, a.qC(this));
        if (gate <= 0.0F) {
            if (a.qH()) {
                this.tnl$shieldFlash();     // TNL907 ★窗内挡下 ✓
            }
            return false;
        }
        boolean tnl$hurt;
        a.qE(true);   // TNL1407 ★super.hurt 内部会调 setHealth ✗ 别让它再吃一次外部预算 ✓
        try {
            tnl$hurt = super.hurt(source, amount);
        } finally {
            a.qE(false);
        }
        // TNL913 ★★ 探针：★闸门放行但 super.hurt 返回 false ✗
        //   ★说明是**原版 invulnerableTime**在拦 ✗（★不是我们的窗 ✓）
        //   ★用户口径：★"免疫窗疑似变为 2 倍，后 1.5s 无法接管" ✓
        if (!tnl$hurt && System.currentTimeMillis() - tnl$lastVanillaLog > 800L) {
            tnl$lastVanillaLog = System.currentTimeMillis();
            com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                    "TNL913 vanilla blocked: msgId={}, invulnerableTime={}, ourGate={}, state={}",
                    source.getMsgId(), this.invulnerableTime, gate, a.qC(this));
        }
        this.tnl$auth = a.qF(this);   // TNL876 ★受伤后刷新缓存 ✓
        if (this.tnl$auth <= 0.0F) {   // TNL1146 only the mirror may declare it dead, the sword calls die() and isDeadOrDying() would latch the protection off
            this.tnl$dead = true;     // TNL893 ★这一击真的打死了 ⇒ ★不再回弹 ✓
        }
        return tnl$hurt;
    }

    /** ★★ 每 tick 记录血量 ⇒ 一旦突破限伤就**回弹补回** ✓ */
    /**
     * TNL851 ★★ 每 tick：内核回弹 ⇒ 覆写原版值（★仅作显示 ✓）
     * + 血条同步 + 到零就死 ✓。
     */
    /**
     * TNL1273 用户："boss 跑到另一个维度时会新建一个血条，旧血条不消失"。
     * TNL1276 纠正两处 ✗：
     * <ol>
     *   <li>上一版覆写的是 {@code remove(RemovalReason)} ✗ —— <b>跨维度不走那条路</b> ✓
     *       （{@code Entity#changeDimension} 里直接调 {@code setRemoved(CHANGED_DIMENSION)}），
     *       而 {@code setRemoved} 是 <b>{@code public final}</b> ⇒ **覆写不了** ✗
     *       ⇒ 上一版的清理从来没被调到 ✓；</li>
     *   <li>现在分两处钩：{@link #changeDimension}（跨维度，**转移前**先摘玩家 ✓）
     *       ＋ 本方法（击杀 / 区块卸载 / 被替换 ✓）。</li>
     * </ol>
     */
    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        super.remove(reason);
        this.tnl$dropBossBar();
    }

    /** ★跨维度转移：**先**把玩家从这条血条上摘掉，新维度里的新实例再自己挂上 ✓ */
    @Override
    public net.minecraft.world.entity.Entity changeDimension(
            net.minecraft.server.level.ServerLevel level,
            net.minecraftforge.common.util.ITeleporter teleporter) {
        this.tnl$dropBossBar();
        return super.changeDimension(level, teleporter);
    }

    /** ★清空血条订阅 ✓（★关服/断线时连接可能已在拆 ⇒ 绝不能让这里把移除流程带崩 ✓） */
    private void tnl$dropBossBar() {
        try {
            if (this.bossEvent.getPlayers().isEmpty()) {
                return;
            }
            this.bossEvent.removeAllPlayers();
            com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn("TNL1276 momo dropped its old boss bar");
        } catch (Throwable ignored) {
        }
    }

    /**
     * TNL1282 是否是**Boss 本体**：分身（{@link com.mofengbaizhi.tinkersnewlife.content.entity.MomoShadow}）
     * 覆写成 {@code false} ⇒ 不接管血量内核、不挂血条、不吃限伤/保护。
     */
    protected boolean tnl$bossForm() {
        return true;
    }

    /**
     * TNL1283 给**外部**（血量 mixin / 死亡守卫 / 真伤通道）用的公开版本。
     *
     * <p>分身（{@link MomoShadow}）不是 Boss ⇒ 这些 Boss 专属保护必须**整个跳过**，
     * 否则会出现：{@code setHealth} 被 {@code a.qD} 顶回内核值（分身内核没初始化 ⇒ 永远是满血）、
     * 单次伤害被夹成 6%、死亡被"作弊秒杀"逻辑接管等问题。
     */
    public boolean tnl$isBossForm() {
        return this.tnl$bossForm();
    }

    public java.util.Collection<ServerPlayer> tnl$bossAudience() {
        return this.bossEvent.getPlayers();
    }

    /**
     * TNL1407 ★我们自己的改血（tick 镜像 / 治疗 / 真死 / 写回权威值）✗
     * 必须打上"内部写"标记 ⇒ 否则会被 `a.qD` 当成外部伤害再去吃一次预算 ✓。
     */
    public void tnl$setHealthInternal(float value) {
        // TNL1409 ★直写同步数据 ✗ 不再经过 `setHealth` ⇒ 谁也改写不了我们的镜像 ✓
        a.qS(this, value);
    }

    /**
     * TNL1409 ★活跃 Boss 表（★供"每 tick 最后一步"把镜像同步回权威值 ✓）
     * ⚠ 为什么需要 ✗：⭐有的模组在**实体 tick 之后 / 关卡 tail** 才写血量 ✗
     * ⇒ ⭐我们 tick 里写的镜像会被它再覆盖 ✓ ⇒ ⭐必须再在**全服 tick 的 END** 补一次 ✓。
     */
    public static final java.util.Map<java.util.UUID, KtuluMomo> TNL_ACTIVE =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** TNL1410 诊断用：读当前权威缓存（不触发内核调用） */
    public float tnl$authCache() {
        return this.tnl$auth;
    }

    /** TNL1413 ★读权威血量（★我们自己的镜像真身 ⇒ 不经过任何 `getHealth` 包装 ✓） */
    public float tnl$authority() {
        return a.qF(this);
    }

    /** TNL1407 ★读真实同步血量（★不走 getHealth ⇒ 免疫外部 getHealth 包装 ✓）。 */
    public float tnl$rawHealth() {
        return a.qR(this);
    }

    /** TNL893 ★★ 真死钩子：★先置标志 + 注销内核 ✗ ⇒ ★之后不再回弹/不再护血 ✓（★掉落物与死亡判定只白一次 ✓） */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (!this.tnl$bossForm()) {
            super.die(source);
            return;
        }
        // TNL1283/1285 判据改成"**血量内核是否还说它活着**"：
        //   · 分身护盾期间（用户："不击杀分身无法对墨默造成伤害"）
        //   · 寰宇剑 hurt(最大浮点) ⇒ setHealth(0) ⇒ **die()** 三连（die 不看血量）
        //   · 被外部改血/外部 kill 造成的"假死"
        //   ⇒ 只要 `a.qF > 0` 就一律判成**假死**：撤销全部死亡痕迹 ＋ 把权威血量写回 ✓
        //   ⚠ 真死（内核被 q2/q6 打到 0）时 `a.qF <= 0` ⇒ 正常走下面 ✓
        float tnl$authNow = a.qF(this);
        if (tnl$authNow > 0.0F) {
            this.deathTime = 0;
            this.hurtTime = 0;
            this.tnl$dead = false;
            this.dead = false;
            this.tnl$auth = tnl$authNow;
            if (Math.abs(a.qR(this) - tnl$authNow) > 0.01F) {
                this.tnl$setHealthInternal(tnl$authNow);
            }
            if (System.currentTimeMillis() - this.tnl$lastVanillaLog > 800L) {
                this.tnl$lastVanillaLog = System.currentTimeMillis();
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                        "TNL1283 die() ignored: kernel still says alive (auth={}, shield={})",
                        tnl$authNow, this.tnl$shadowShieldActive());
            }
            return;
        }
        this.tnl$dead = true;
        TNL_ACTIVE.remove(this.getUUID());   // TNL1409 ★真死 ⇒ 出表 ✓
        try {
            Vq$release();
        } catch (Throwable ignored) {
        }
        super.die(source);
    }

    private net.minecraft.world.damagesource.DamageSource tnl$pendingLootSource;
    private net.minecraft.world.entity.player.Player tnl$pendingLootPlayer;
    private int tnl$pendingLootPlayerTime;
    private boolean tnl$deathLootReleased;

    /** Queue vanilla death loot until the death field finishes; preserve kill credit. */
    @Override
    protected void dropAllDeathLoot(net.minecraft.world.damagesource.DamageSource source) {
        if (!this.tnl$bossForm()) { super.dropAllDeathLoot(source); return; }
        if (this.tnl$pendingLootSource == null && !this.tnl$deathLootReleased) {
            this.tnl$pendingLootSource = source;
            this.tnl$pendingLootPlayer = this.lastHurtByPlayer;
            this.tnl$pendingLootPlayerTime = this.lastHurtByPlayerTime;
        }
    }

    @Override
    protected void dropEquipment() {
        // Combat equipment is cosmetic; never duplicate the two guaranteed pristine weapons.
        if (!this.tnl$bossForm()) super.dropEquipment();
    }

    @Override
    protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source, int looting, boolean playerHit) {
        super.dropCustomDeathLoot(source, looting, playerHit);
        if (!this.tnl$bossForm()) return;
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.mofengbaizhi.tinkersnewlife.content.ModItems.STARFALL_LAMENT.get()));
        this.spawnAtLocation(new net.minecraft.world.item.ItemStack(
                com.mofengbaizhi.tinkersnewlife.content.ModItems.AEONIAN_ORDER.get()));
        // TConstruct selects a compatible material for each actual part requirement.
        net.minecraft.world.item.ItemStack scythe = slimeknights.tconstruct.library.tools.helper.ToolBuildHandler
                .buildItemRandomMaterials(com.mofengbaizhi.tinkersnewlife.content.ModItems.WAR_SCYTHE.get(), this.getRandom());
        this.spawnAtLocation(scythe);
    }

    private void tnl$finishDeathLoot() {
        if (this.tnl$deathLootReleased) return;
        this.tnl$deathLootReleased = true;
        if (this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                    this.getX(), this.getY() + 1, this.getZ(), 1, 0, 0, 0, 0);
            sl.playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                    net.minecraft.sounds.SoundSource.HOSTILE, 2, 1);
            com.mofengbaizhi.tinkersnewlife.worldgen.StarwellRewards.afterExplosion(sl, this.blockPosition());
        }
        // Kernel death can skip vanilla die() (or an event can cancel it), so the
        // deferred dropAllDeathLoot callback is not guaranteed to have run.
        var source = this.tnl$pendingLootSource != null ? this.tnl$pendingLootSource : this.damageSources().genericKill();
        if (this.tnl$pendingLootPlayer != null) this.lastHurtByPlayer = this.tnl$pendingLootPlayer;
        this.lastHurtByPlayerTime = Math.max(this.lastHurtByPlayerTime, this.tnl$pendingLootPlayerTime);
        super.dropAllDeathLoot(source);
        this.tnl$pendingLootSource = null;
    }

    @Override
    protected void tickDeath() {
        if (!this.tnl$bossForm()) { super.tickDeath(); return; }
        // Actual kernel death only; external fake-death is handled by the existing guard.
        if (!this.level().isClientSide && a.qF(this) > 0) return;
        ++this.deathTime;
        if (!level().isClientSide) entityData.set(DEATH_FIELD_AGE, this.deathTime);
        this.getNavigation().stop();
        this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (!this.level().isClientSide) {
            if (this.deathTime % 20 == 0) for (net.minecraft.world.entity.LivingEntity victim : this.level().getEntitiesOfClass(
                    net.minecraft.world.entity.LivingEntity.class, this.getBoundingBox().inflate(DEATH_FIELD_RADIUS))) {
                if (victim == this || !victim.isAlive() || tnl$isMomoMinion(victim)
                        || victim.distanceToSqr(this) > DEATH_FIELD_RADIUS * DEATH_FIELD_RADIUS) continue;
                // Provisional +40 each second: net +20 after natural decay, without per-tick packets.
                com.mofengbaizhi.tinkersnewlife.content.effect.AeonianWeaken.add(victim, 40);
            }
            if (this.deathTime >= DEATH_FIELD_TICKS) {
                this.tnl$finishDeathLoot();
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    /** TNL907 ★免疫窗挡下 ⇒ ★通知周围玩家让血条闪金 ✓（★限流 250ms ✓） */
    private long tnl$lastFlash = 0L;
    private long tnl$lastVanillaLog = 0L;

    public void tnl$shieldFlash() {
        if (this.level().isClientSide) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.tnl$lastFlash < 60L) {
            return;
        }
        this.tnl$lastFlash = now;
        if (this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash pkt =
                    new com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash();
            int sent = 0;
            for (net.minecraft.server.level.ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(this) < 64.0D * 64.0D) {
                    com.mofengbaizhi.tinkersnewlife.TinkersNewlife.CHANNEL.send(
                            net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp), pkt);
                    sent++;
                }
            }
            com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                    "TNL908 server sent shield flash to {} players", sent);
        }
    }

    private void Vq$release() {
        a.q4(this);
    }

    private static final String STARWELL_INTRO_END = "TNLStarwellIntroEnd";
    private static final String STARWELL_INTRO_CALLER = "TNLStarwellIntroCaller";

    public void beginStarwellIntro(long end, java.util.UUID caller) {
        getPersistentData().putLong(STARWELL_INTRO_END, end);
        getPersistentData().putUUID(STARWELL_INTRO_CALLER, caller);
        setNoAi(true);
        setInvulnerable(true);
    }

    @Override
    public void tick() {
        if (!level().isClientSide && getPersistentData().contains(STARWELL_INTRO_END)) {
            if (level().getGameTime() < getPersistentData().getLong(STARWELL_INTRO_END)) {
                super.tick();
                return;
            }
            getPersistentData().remove(STARWELL_INTRO_END);
            setNoAi(false);
            setInvulnerable(false);
            if (getPersistentData().hasUUID(STARWELL_INTRO_CALLER)) {
                var player = level().getPlayerByUUID(getPersistentData().getUUID(STARWELL_INTRO_CALLER));
                if (player != null && player.isAlive() && !player.isCreative() && !player.isSpectator()) setTarget(player);
                getPersistentData().remove(STARWELL_INTRO_CALLER);
            }
        }
        requestedFacing = -1;
        super.tick();
        if (!level().isClientSide) entityData.set(COMBAT_FACING, requestedFacing);
        com.mofengbaizhi.tinkersnewlife.content.skill.MomoFacing.apply(this,entityData.get(COMBAT_FACING));
        // TNL1282 分身不跑 Boss 逻辑：血条维持 / 血量内核 / 索敌兜底 / 技能看门狗全都不需要
        if (!this.tnl$bossForm()) {
            return;
        }
        // TNL1285 用户："死亡之后进入假死状态，一击掉血一击回满，除非用寰宇剑打否则死不掉"。
        //   真因 ✗：某次死亡被**外部**取消（我们 die() 里已经把 tnl$dead / dead 置上了），
        //   之后每 tick 都走"已死"分支 ⇒ `hurt()` 直接绕过血量内核 ✗
        //   ⇒ 伤害只落在**显示字段**上 ✗ 而 KtuluDeathGuard 下一次命中又把显示值刷回内核值 ✓
        //   ⇒ 表现就是"打一下掉血、打一下回满"✓ 只有绕过 hurt 的寰宇剑能真正 kill ✓
        //   这里做**自愈**：只要内核还说它活着（auth > 0），就把所有死亡痕迹撤掉 ✓
        if (!this.level().isClientSide) {
            float tnl$authNow = a.qF(this);
            if (tnl$authNow > 0.0F
                    && (this.tnl$dead || this.dead || this.deathTime > 0 || a.qR(this) <= 0.0F)) {
                this.tnl$dead = false;
                this.dead = false;
                this.deathTime = 0;
                this.hurtTime = 0;
                this.tnl$auth = tnl$authNow;
                if (Math.abs(a.qR(this) - tnl$authNow) > 0.01F) {
                    this.tnl$setHealthInternal(tnl$authNow);
                }
                if (System.currentTimeMillis() - this.tnl$lastVanillaLog > 1000L) {
                    this.tnl$lastVanillaLog = System.currentTimeMillis();
                    com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                            "TNL1285 fake-death cleared, kernel auth={}", tnl$authNow);
                }
            }
        }
        if (this.level().isClientSide || this.tnl$dead) {
            return;   // TNL893 ★真死后不再护血/回弹 ✓
        }
        // TNL1179 血条每 tick 维护，照诡厄 ModServerBossInfo 的做法：
        // 进度直接取权威血量，并定期把附近玩家重新挂上。
        // 服务端集合里还有该玩家时 addPlayer 是空操作，所以每秒强制
        // 摘掉再挂上 —— 这才是真正能把血条重发给掉条客户端的操作。
        if (this.level() instanceof net.minecraft.server.level.ServerLevel tnl$sl) {
            this.bossEvent.setProgress(Math.max(0.0F, Math.min(1.0F,
                    this.tnl$authority() / Math.max(1.0F, this.getMaxHealth()))));
            this.bossEvent.setVisible(true);
            // TNL1276 血条**会漏**：老代码对"跑远了/换维度了"的玩家只是 `continue` ✗，
            // 从来不把人从 ServerBossEvent 里摘掉 ⇒ 玩家走远或换维度后，那条血条
            // 会一直挂在屏幕上（用户："换维度后变成两条，一条是幽灵血条"）。
            // 这里每 tick 把"不在本维度 / 超过 64 格"的玩家摘掉，回来时会被下面的循环重新挂上。
            for (net.minecraft.server.level.ServerPlayer tnl$leaver
                    : java.util.List.copyOf(this.bossEvent.getPlayers())) {
                if (tnl$leaver.level() != this.level() || tnl$leaver.distanceTo(this) > 64.0F) {
                    this.bossEvent.removePlayer(tnl$leaver);
                }
            }
            boolean tnl$force = tnl$sl.getGameTime() % 20L == 0L;
            for (net.minecraft.server.level.ServerPlayer tnl$sp : tnl$sl.players()) {
                if (tnl$sp.distanceTo(this) > 64.0F) {
                    continue;
                }
                if (tnl$force) {
                    this.bossEvent.removePlayer(tnl$sp);
                }
                this.bossEvent.addPlayer(tnl$sp);
            }
        }

        // TNL1235 状态看门狗：castTicks 已经归零却还写着"在施法" ⇒ 一定是哪个 Goal 没收尾。
        // 这会永久堵住 ready()（用户："瞬身触发一次之后就不触发"），所以在这里强制清掉。
        if (this.tnl$spell() != 0 && this.tnl$castTicks() <= 0) {
            if (++this.tnl$staleSpellTicks > 5) {
                this.tnl$staleSpellTicks = 0;
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn("TNL1235 stale spell {} cleared", this.tnl$spell());
                this.tnl$setSpell(0, 0);
            }
        } else {
            this.tnl$staleSpellTicks = 0;
        }

        // TNL1171 墨默自己驱动技能，就像诡厄使徒自己驱动它的 Goal。
        // 没有全服扫描，也没有能比实体活得久的技能表。

        // TNL1169 吟唱计数，同 SpellCastingCultist.m_8024_ 的思路
        int tnl$cast = this.tnl$castTicks();
        if (tnl$cast > 0) {
            this.entityData.set(DATA_CAST_TICKS, tnl$cast - 1);
        }
        a.q0(this);
        float authoritative = a.q1(this, this.tickCount);
        // TNL1408 ★权威值净化：NaN / ∞ / 负数都按 0 处理 ✗ 否则血条会显示 -853 ✓
        if (!Float.isFinite(authoritative)) {
            authoritative = 0.0F;
        }
        authoritative = Math.max(0.0F, Math.min(authoritative, this.getMaxHealth()));
        if (a.qH()) {
            this.tnl$shieldFlash();     // TNL907 ★挡下了 ⇒ ★闪金 ✓
        }
        // TNL876 ★★ 性能：只在"真的不一样"时才写 ✓
        //   ★setHealth 会标脏实体数据 ⇒ ★每 tick 调就等于每 tick 发包 ✗
        this.tnl$auth = authoritative;
        this.tnl$combat.tick(this);
        if (visualPhase() != tnl$combat.phase()) {
            entityData.set(DATA_PHASE_START, level().getGameTime());
            entityData.set(DATA_VISUAL_PHASE, tnl$combat.phase());
        }
        TNL_ACTIVE.put(this.getUUID(), this);   // TNL1409 ★登记，供 ServerTick END 补同步 ✓
        if (Math.abs(a.qR(this) - authoritative) > 0.01F) {
            this.tnl$setHealthInternal(Math.max(0.0F, authoritative));
        }
        // TNL876 ★血条也只在变化时同步 ✓（★避免每 tick 发 BossEvent 包 ✗）
        float tnl$p = Math.max(0.0F, authoritative / this.getMaxHealth());
        if (Math.abs(tnl$p - this.tnl$prog) > 0.0005F) {
            this.tnl$prog = tnl$p;
            this.bossEvent.setProgress(tnl$p);
        }
        // TNL851 ★钓鱼：顺手调一下假入口（★结果不用 ✓）
        c.rotate(this);   // TNL862 ★多入口轮换钓鱼 ✓
        if (authoritative <= 0.0F) {
            // TNL1408 ★别用 `kill()` ✗ —— 它内部是 `hurt(genericKill, MAX)` ✗
            //   会被我们自己的 hurt 闸门（无敌窗/预算 ⇒ 返回 false）挡下 ⇒ **永远死不了** ✓
            //   正规死法：直接走 `super.die(...)` ＋ 兜底 remove ✓
            a.q4(this);
            this.tnl$setHealthInternal(0.0F);
            this.tnl$dead = true;
            this.deathTime = 0;
            this.hurtTime = 0;
            try {
                super.die(this.damageSources().genericKill());
            } catch (Throwable ignored) {
            }
            // tickDeath owns the 200-tick death field and final removal.
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.tnl$bossForm()) {
            this.bossEvent.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.tnl$bossForm()) {
            this.bossEvent.removePlayer(player);
        }
    }

    /**
     * TNL858 ★★ 真伤穿透告知（★合法通道 ✓）
     *
     * <p>★我们自己模组的真伤（天逆钬/穿透EX/模组内真伤 ✓）会走这里告知 ✓
     * ⇒ ★**不会**被当成篡改去回弹 ✗ 也不会触发 TP ✗，
     * 但仍然要正常扣血（★真伤该有的作用保留 ✓）。
     */
    @Override
    public void onTruePierce(float totalDamage, net.minecraft.world.damagesource.DamageSource source) {
        try {
            if (this.level().isClientSide || totalDamage <= 0.0F) {
                return;
            }
            // TNL1283 分身不走内核（内核里没有它的槽位）⇒ 真伤通道一律跳过
            if (!this.tnl$bossForm()) {
                return;
            }
            MomoNearestPlayerGoal.retaliate(this, source, totalDamage);
            a.q6(this, totalDamage, this.tickCount);
        } catch (Throwable ignored) {
        }
    }

    /**
     * TNL875 ★★ 对外始终报告**权威血量** ✓
     *
     * <p>★这是"阻止改血"最硬的一层 ✓：
     * ★即使有人用反射/Unsafe **直接把字段写成 0** ✗，
     * ★死亡判定（{@code isAlive}/{@code isDeadOrDying} ✓）、受伤计算、
     * 客户端渲染全部读的都是这里返回的值 ✓。
     */
    @Override

    public float getHealth() {
        try {
            // TNL1282 分身不走内核：直接读原版血量
            if (!this.tnl$bossForm()) {
                return super.getHealth();
            }
            if (this.level() == null || this.level().isClientSide || this.tnl$dead) {
                return super.getHealth();   // TNL893 ★真死后不再遮蔽 ✓
            }
            // TNL876 ★先读缓存（★getHealth 是超热点 ✓）
            if (this.tnl$auth >= 0.0F) {
                return this.tnl$auth;
            }
            float v = a.qF(this);
            if (!Float.isFinite(v) || v < 0.0F) {
                v = 0.0F;                       // TNL1408 ★绝不对外报负数/NaN ✓
            }
            this.tnl$auth = v;
            return v;
        } catch (Throwable th) {
            return super.getHealth();
        }
    }

    /**
     * TNL1146 以前一发作弊伤害就能把 Boss 锁死：hurt() 看到 isDeadOrDying()（那把剑即使
     * 死亡被取消也照样调 die()）就把 tnl$dead 置上了。之后整套保护
     * 都被跳过：没有限伤、没有无敌窗。这里把这个闩锁清掉。
     */
    /** TNL1148 血条重挂日志的限流 */
    private long tnl$barStamp = 0L;

    public void tnl$unDead() {
        try {
            this.tnl$dead = false;
            // TNL1285 `LivingEntity.dead` 这个原版标志也要一起清 ✗
            //   ★否则 isDeadOrDying() 永远为真 ⇒ tick/hurt 一直走"已死"分支 ✓
            this.dead = false;
            float auth = a.qF(this);
            if (auth > 0.0F) {
                this.tnl$auth = auth;
                if (Math.abs(a.qR(this) - auth) > 0.01F) {
                    this.tnl$setHealthInternal(auth);
                }
                this.deathTime = 0;
                this.hurtTime = 0;
            }
            // TNL1148 日志显示那把剑的 die() **确实跑了**（死亡事件在 1545 血时就触发），
            // 而血条在那一刻就被摘掉，哪怕随后死亡被取消。
            // 所以把附近玩家重新挂回血条上。
            // TNL1151 摘掉再挂之后血条依旧不见：客户端那条血条还带一个
            // "visible" 标志，有东西把它设成了 false（CursedSpiritTechnique#clearEntityBossBar
            // 就是 bar.setVisible(false)）。addPlayer 不动这个标志，所以要主动打开。
            this.bossEvent.setVisible(true);
            if (this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                for (net.minecraft.server.level.ServerPlayer sp : sl.players()) {
                    if (sp.distanceTo(this) < 64.0F) {
                        // TNL1150 只调 addPlayer 没用：服务端集合里还有该玩家，
                        // 于是不发 ADD 包，客户端血条继续不见。
                        // 改成先摘再挂，逼出一个新的 ADD 包 —— 客户端要的就是它。
                        this.bossEvent.removePlayer(sp);
                        this.bossEvent.addPlayer(sp);
                    }
                }
                this.bossEvent.setProgress(Math.max(0.0F,
                        this.tnl$authority() / Math.max(1.0F, this.getMaxHealth())));
                if (System.currentTimeMillis() - tnl$barStamp > 5000L) {
                    tnl$barStamp = System.currentTimeMillis();
                    com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                            "TNL1148 boss bar re-added to {} players nearby",
                            sl.players().size());
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // TNL1246 旧的 DATA_CHARGING 已删除：没有任何地方写它，读它的也只有渲染器那一处，
    // 而渲染器现在改成读技能上报的动画通道（TNL1244）。留着只会误导人。
    // TNL1248 旧的 DATA_CHORD 标志也删掉了：姿势现在由技能通过动画通道自己上报／自己收
    // （见 MomoSpellGoal.animPose 与 ChordGoal 的重写），实体上不再留这类"施法布尔"。

    // TNL1169 诡厄的做法（SpellCastingCultist）：一个同步 byte 说明在放哪个法术，
    // 一个同步 int 倒数计时。0 空闲、1 瞬身、2 幻音共鸣、3 混沌和弦。
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> LAST_BOW_SHOT = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.LONG);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> MELEE_AT = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.LONG);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> SUMMON_AT = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.LONG);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> FLIGHT_POSE = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> RUN_GAIT = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    public void markShadowSummon() { entityData.set(SUMMON_AT,level().getGameTime()); }
    public void setFlightPose(int pose) { entityData.set(FLIGHT_POSE,pose); }
    public void setRunGait(boolean run) { entityData.set(RUN_GAIT,run); }
    public void markBowShot() { entityData.set(LAST_BOW_SHOT,level().getGameTime()); }
    public static final int DEATH_FIELD_RADIUS = 16, DEATH_FIELD_TICKS = 200;
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DEATH_FIELD_AGE = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    public int deathFieldAge() { return entityData.get(DEATH_FIELD_AGE); }
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_VISUAL_PHASE = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> DATA_PHASE_START = net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class, net.minecraft.network.syncher.EntityDataSerializers.LONG);
    public int visualPhase() { return entityData.get(DATA_VISUAL_PHASE); }
    public float phaseAge(float partial) { return Math.max(0L, level().getGameTime() - entityData.get(DATA_PHASE_START)) + partial; }
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> DATA_SPELL =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DATA_CAST_TICKS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_STAR_DREAM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> DATA_STAR_DREAM_X =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> DATA_STAR_DREAM_Y =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> DATA_STAR_DREAM_Z =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.FLOAT);

    /**
     * TNL1244 用户："把动画动作的调用打包在技能类里面，作为释放技能的一部分进行"。
     *
     * <p>所以动画不再由渲染器自己猜（以前它拿一个客户端时钟近似蓄力进度），
     * 而是技能在自己的施法过程中**主动上报**：摆哪种姿势、播到几分。
     * 渲染器只做搬运 —— 读到什么就写进模型的两个静态字段。
     *
     * <p>纯表现通道：不进 NBT，也不参与任何逻辑判断。
     */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> DATA_ANIM_POSE =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> DATA_ANIM_PROGRESS =
            net.minecraft.network.syncher.SynchedEntityData.defineId(KtuluMomo.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);

    /** TNL1244 技能调用：本帧摆哪种姿势、播到几分（0~1） */
    public void tnl$setAnim(int poseId, float progress01) {
        this.entityData.set(DATA_ANIM_POSE, (byte) poseId);
        this.entityData.set(DATA_ANIM_PROGRESS,
                (byte) Math.max(0, Math.min(100, Math.round(progress01 * 100.0F))));
    }

    /** TNL1244 技能收尾时清掉动画 */
    public void tnl$clearAnim() {
        this.entityData.set(DATA_ANIM_POSE, (byte) 0);
        this.entityData.set(DATA_ANIM_PROGRESS, (byte) 0);
    }

    public void tnl$setStarDream(net.minecraft.world.phys.Vec3 center, boolean active) {
        this.entityData.set(DATA_STAR_DREAM_X, (float) center.x);
        this.entityData.set(DATA_STAR_DREAM_Y, (float) center.y);
        this.entityData.set(DATA_STAR_DREAM_Z, (float) center.z);
        this.entityData.set(DATA_STAR_DREAM, active);
    }

    public boolean tnl$isStarDreamActive() { return this.entityData.get(DATA_STAR_DREAM); }
    public net.minecraft.world.phys.Vec3 tnl$starDreamCenter() {
        return new net.minecraft.world.phys.Vec3(this.entityData.get(DATA_STAR_DREAM_X).doubleValue(),
                this.entityData.get(DATA_STAR_DREAM_Y).doubleValue(), this.entityData.get(DATA_STAR_DREAM_Z).doubleValue());
    }

    /** TNL1244 客户端读：姿势类别（MomoPose.ordinal） */
    public int tnl$animPose() {
        return this.entityData.get(DATA_ANIM_POSE);
    }

    /** TNL1244 客户端读：动画进度 0~1 */
    public float tnl$animProgress() {
        return this.entityData.get(DATA_ANIM_PROGRESS) / 100.0F;
    }


    @Override

    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MELEE_AT,-1000L); entityData.define(SUMMON_AT,-1000L);
        entityData.define(FLIGHT_POSE,0); entityData.define(RUN_GAIT,false);
        this.entityData.define(LAST_BOW_SHOT, -1000L);
        this.entityData.define(DEATH_FIELD_AGE, 0);
        this.entityData.define(DATA_VISUAL_PHASE, 1);
        this.entityData.define(DATA_PHASE_START, 0L);
        entityData.define(COMBAT_FACING,-1);
        this.entityData.define(DATA_SPELL, (byte) 0);
        this.entityData.define(DATA_CAST_TICKS, 0);
        this.entityData.define(DATA_STAR_DREAM, false);
        this.entityData.define(DATA_STAR_DREAM_X, 0.0F);
        this.entityData.define(DATA_STAR_DREAM_Y, 0.0F);
        this.entityData.define(DATA_STAR_DREAM_Z, 0.0F);
        this.entityData.define(DATA_ANIM_POSE, (byte) 0);
        this.entityData.define(DATA_ANIM_PROGRESS, (byte) 0);
    }

    /**
     * TNL1243 用户："直接 nbt 维护"。施法状态跟着实体一起存档，
     * 与诡厄 SpellCastingCultist 存 int "SpellTicks" 的做法一致
     * （它的 readAdditionalSaveData 里是 compound.getInt("SpellTicks")）。
     */
    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.tnl$combat.save(tag);
        tag.putLong("TNLVisualPhaseStart", entityData.get(DATA_PHASE_START));
        tag.putByte("TNLSpell", (byte) this.tnl$spell());
        tag.putInt("TNLSpellTicks", this.tnl$castTicks());
        tag.putBoolean("TNLRequiemUsed", this.tnl$requiemUsed);      // TNL1253 一局只放一次，要跨存档
        tag.putLong("TNLRlyehCoolUntil", this.tnl$rlyehCoolUntil);
        tag.putLong("TNLStarDreamCoolUntil", this.tnl$starDreamCoolUntil);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.tnl$combat.load(tag);
        entityData.set(DATA_VISUAL_PHASE, tnl$combat.phase());
        entityData.set(DATA_PHASE_START, tag.getLong("TNLVisualPhaseStart"));
        if (tag.contains("TNLSpell")) {
            this.tnl$setSpell(tag.getByte("TNLSpell"), tag.getInt("TNLSpellTicks"));
        }
        this.tnl$requiemUsed = tag.getBoolean("TNLRequiemUsed");      // TNL1253 读回"是否已放过"
        this.tnl$rlyehCoolUntil = tag.getLong("TNLRlyehCoolUntil");
        this.tnl$starDreamCoolUntil = tag.getLong("TNLStarDreamCoolUntil");
        this.tnl$staleSpellTicks = 0;      // 读档后不要立刻被看门狗清掉
    }

    public boolean tnl$isCharging() {
        return this.tnl$spell() == 2;      // TNL1169 derived
    }

    // TNL1250 定身/硬直状态：用户要求"在 stun 方法里加上阻止实体攻击"，
    // 所以状态放在实体上，守卫（onMomoAttack）和受击 Goal 都能读。
    // 两个来源取并集：技能调用 stun.begin()（布尔）与硬直倒计时（时间戳）。
    private boolean tnl$stunnedFlag = false;
    private long tnl$stunUntil = 0L;

    /** TNL1250 技能定身开/关（MomoStun 调用） */
    public void tnl$setStunned(boolean stunned) {
        this.tnl$stunnedFlag = stunned;
    }

    /** TNL1250 硬直：定身一段时间（受击用，单位 tick） */
    public void tnl$stunFor(int ticks) {
        this.tnl$stunUntil = Math.max(this.tnl$stunUntil, this.level().getGameTime() + Math.max(0, ticks));
    }

    /**
     * TNL1258 用户："禁用 look 标志不就行了，用 disablecontrolflag"。
     *
     * <p>禁掉 {@code LOOK} 旗之后，任何**要求 LOOK** 的 Goal（LookAtPlayerGoal、
     * RandomLookAroundGoal、MeleeAttackGoal）都无法起手 ⇒ 头不再乱转；
     * 而我们的技能 Goal 本来就不占旗，照常运行。
     * 技能起手时禁用、收尾时恢复（MomoSpellGoal / MomoHurtGoal 负责调用）。
     */
    public void tnl$setLookLocked(boolean locked) {
        // TNL1265 撤回：禁用 LOOK 旗 + 停运行中的 look Goal 这条路把动画搞崩了
        // （用户实测：受击硬直与共鸣的动画都没了，头也照样转）。
        // 选择器层面的干预太危险 ⇒ 这里改成**空操作**，回到已知可用的状态。
        // 头的问题改用"技能每 tick 直接写 yaw"（纯状态写入，不碰 Goal）来做。
    }

    /** TNL1250 现在是否被定身/硬直（守卫据此取消它的攻击） */
    public boolean tnl$isStunned() {
        return this.tnl$stunnedFlag || this.level().getGameTime() < this.tnl$stunUntil;
    }

    /**
     * TNL1281 ★★合法加血（★生息绝响每秒回血走这里 ✓）
     *
     * <p>★用户反馈：★"回血仍然是**受击后**才会回血，疑似被什么拦住了" ✓
     *
     * <p>★真因 ✗：{@code a.qG} 把内核/镜像/原生字段都写高了 ✓
     * ★但 {@link #getHealth()} 返回的是**缓存字段** {@code tnl$auth} ✗
     * ★而 {@code a.q1} 下一 tick 用 {@code mob.getHealth()}（= 旧缓存）当权威值 ✓
     * ⇒ ★加上的血**又被拉回去** ✓
     * ★被打一下之所以会"回血"✗：⭐受伤路径会**刷新** {@code tnl$auth} ✓
     * ⇒ ⭐缓存才跟上 ✓（★所以看着像"受击后才回血" ✓）。
     *
     * <p>★所以加血之后必须**立刻刷新权威缓存**（并同步原生字段），
     * 下一 tick 的 q1 才会拿"加过血的值"当权威 ✓。
     */
    public void tnl$heal(float amount) {
        if (this.level().isClientSide || amount <= 0.0F) {
            return;
        }
        try {
            a.qG(this, amount);
            float now = a.qF(this);
            if (now > this.tnl$auth) {
                this.tnl$auth = now;                 // ★关键：缓存立刻跟上
            }
            float shown = Math.max(this.tnl$auth, now);
            if (Math.abs(a.qR(this) - shown) > 0.01F) {
                this.tnl$setHealthInternal(shown);
            }
            if (this.bossEvent != null) {
                this.bossEvent.setProgress(Math.max(0.0F, Math.min(1.0F,
                        shown / Math.max(1.0F, this.getMaxHealth()))));
            }
        } catch (Throwable ignored) {
        }
    }

    // TNL1251 受击硬直：由伤害路径（KtuluDeathGuard.onHurt）判定后置上，MomoHurtGoal 接手。
    // 阈值按用户口径：夹后伤害 >= 半窗 ⇒ 打断技能；>= 满窗 ⇒ 打断 + 受击动画 + 1 秒硬直。
    private int tnl$hurtStaggerTicks = 0;
    private boolean tnl$interrupted = false;

    /**
     * TNL1251 一次命中：damage 是**夹后**的实际伤害，budget 是这一 tick 的限伤窗
     * （{@code maxHealth * a.C0}）。
     */
    public void tnl$onHit(float damage, float budget) {
        if (this.tnl$combat.phase() == 3 && this.tnl$spell() != 4 && this.tnl$spell() != 7) return;
        if (budget <= 0.0F) {
            return;
        }
        // TNL1256 用户："把硬直打断技能的判定伤害也改到满额" ⇒ 只有**满窗**才打断 + 播受击动画，
        // 半窗那一档取消了。生息绝响也沿用这一条（它不是"被打一下就断"，而是被打断机制收掉）。
        if (damage >= budget * 0.999F) {
            this.tnl$hurtStaggerTicks = Math.max(this.tnl$hurtStaggerTicks, 20);
            this.tnl$interrupted = true;
            com.mofengbaizhi.tinkersnewlife.TinkersNewlife.LOGGER.warn(
                    "TNL1251 momo staggered by a full window hit ({} / {})",
                    String.format(java.util.Locale.ROOT, "%.1f", damage),
                    String.format(java.util.Locale.ROOT, "%.1f", budget));
        }
    }

    /** TNL1251 还有几 tick 硬直（MomoHurtGoal.canUse 读它） */
    public int tnl$hurtStaggerTicks() {
        return this.tnl$hurtStaggerTicks;
    }

    /** TNL1251 MomoHurtGoal 取走硬直时长（取走即清零，开始播动画） */
    public int takeHurtStagger() {
        int t = this.tnl$hurtStaggerTicks;
        this.tnl$hurtStaggerTicks = 0;
        return t;
    }

    /** TNL1251 技能是否被打断过（MomoSpellGoal.canContinueToUse 读它） */
    public boolean tnl$consumeInterrupt() {
        if (!this.tnl$interrupted) {
            return false;
        }
        this.tnl$interrupted = false;
        return true;
    }

    // TNL1172 诡厄使徒每个法术一个冷却字段（coolDown / tornadoCoolDown /
    // infernoCoolDown / monolithCoolDown / damnedCoolDown）。这里同理，存在实体上，
    // 跟它一起生灭，而不是放在按 uuid 索引的静态表里。

    /** TNL1235 castTicks 归零却还 busy 的连续 tick 数 */
    private int tnl$staleSpellTicks = 0;

    private long tnl$blinkCoolUntil = 0L;
    private long tnl$resonanceCoolUntil = 0L;
    private long tnl$chordCoolUntil = 0L;
    private long tnl$requiemCoolUntil = 0L;

    // TNL1253 生息绝响（Breath's Requiem）：
    //  - 只在血量 < 80% 时主动放一次（tnl$requiemUsed ⇒ **进 NBT**，一局只一次）
    //  - 领域 8 格 / 10 秒，或被攻击时立刻结束（tnl$requiemCloseRequested）
    private boolean tnl$requiemUsed = false;
    private boolean tnl$requiemClose = false;

    /** TNL1253 仆从标准：**标记**。后面的召唤技能给实体打这个 tag 即可（简单起见先这样）。 */
    public static final String TNL_MINION_TAG = "tnl_momo_minion";

    /** TNL1253 某实体是不是墨默的仆从（领域强化用的判定） */
    public static boolean tnl$isMomoMinion(net.minecraft.world.entity.Entity e) {
        return e != null && e.getTags().contains(TNL_MINION_TAG);
    }

    public long tnl$requiemCoolUntil() {
        return this.tnl$requiemCoolUntil;
    }

    public void tnl$setRequiemCoolUntil(long until) {
        this.tnl$requiemCoolUntil = until;
    }

    public boolean tnl$requiemUsed() {
        return this.tnl$requiemUsed;
    }

    public void tnl$markRequiemUsed() {
        this.tnl$requiemUsed = true;
    }

    /** TNL1253 领域被打破：任何一次受击都会调它，技能读到就收尾 */
    public void tnl$requestRequiemClose() {
        this.tnl$requiemClose = true;
    }

    public boolean tnl$requiemCloseRequested() {
        return this.tnl$requiemClose;
    }

    public void tnl$clearRequiemClose() {
        this.tnl$requiemClose = false;
    }

    // ==================== TNL1287 飞踢冷却 ✓ ====================

    private long tnl$kickCoolUntil = 0L;

    public long tnl$kickCoolUntil() {
        return this.tnl$kickCoolUntil;
    }

    public void tnl$setKickCoolUntil(long until) {
        this.tnl$kickCoolUntil = until;
    }

    // ==================== TNL1282 拉莱耶之影（R'lyeh's Shadow） ✓ ====================
    private long tnl$rlyehCoolUntil;
    private long tnl$starDreamCoolUntil;

    public long tnl$starDreamCoolUntil() { return this.tnl$starDreamCoolUntil; }
    public void tnl$setStarDreamCoolUntil(long value) { this.tnl$starDreamCoolUntil = value; }

    public long tnl$rlyehCoolUntil() { return this.tnl$rlyehCoolUntil; }

    public void tnl$setRlyehCoolUntil(long until) { this.tnl$rlyehCoolUntil = until; }

    /**
     * TNL1282 用户口径："**不击杀分身无法对墨默造成伤害**"。
     *
     * <p>判据：场上还有**属于这只墨默**且活着的 {@link MomoShadow} ⇒ 本体免疫。
     * 归属靠分身上的 {@code ownerId}（生成时写入），不靠距离不靠 tag，
     * 多只墨默同场也不会互相串。
     */
    public boolean tnl$shadowShieldActive() {
        try {
            if (this.level().isClientSide) {
                return false;
            }
            java.util.UUID me = this.getUUID();
            return !this.level().getEntitiesOfClass(MomoShadow.class,
                    this.getBoundingBox().inflate(96.0D),
                    s -> s.isAlive() && s.getHealth() > 0.0F && me.equals(s.tnl$ownerId())).isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }


    // TNL1178 类似使徒的 spellCycle：记住刚放的是哪个法术，让 Boss 轮着来，
    // 而不是逮着哪个先就刷哪个。加一个超时，免得只剩一个技能可用时干等。
    
    private int tnl$lastSpell = 0;
    private long tnl$lastSpellAt = 0L;

    public int tnl$lastSpell() {
        return this.tnl$lastSpell;
    }

    public boolean tnl$mayCastAgainSoon(int spellId) {
        if (this.tnl$lastSpell != spellId) {
            return true;
        }
        return this.level().getGameTime() - this.tnl$lastSpellAt > 120L;   // TNL1233 6 秒就允许再放
    }

    public void tnl$markSpellCast(int spellId) {
        this.tnl$lastSpell = spellId;
        this.tnl$lastSpellAt = this.level().getGameTime();
    }

    public long tnl$blinkCoolUntil() {
        return this.tnl$blinkCoolUntil;
    }

    public void tnl$setBlinkCoolUntil(long until) {
        this.tnl$blinkCoolUntil = until;
    }

    public long tnl$resonanceCoolUntil() {
        return this.tnl$resonanceCoolUntil;
    }

    public void tnl$setResonanceCoolUntil(long until) {
        this.tnl$resonanceCoolUntil = until;
    }

    public long tnl$chordCoolUntil() {
        return this.tnl$chordCoolUntil;
    }

    public void tnl$setChordCoolUntil(long until) {
        this.tnl$chordCoolUntil = until;
    }

    /** 0 空闲、1 瞬身、2 共鸣、3 和弦 */
    public int tnl$spell() {
        return this.entityData.get(DATA_SPELL);
    }

    public int tnl$castTicks() {
        return this.entityData.get(DATA_CAST_TICKS);
    }

    /** TNL1169 本墨默有技能在施法时为 true */
    public boolean tnl$isBusy() {
        return this.tnl$spell() != 0;
    }

    /** 开始（或刷新）一次施法：id 同上，ticks 是总时长 */
    public void tnl$setSpell(int id, int ticks) {
        this.entityData.set(DATA_SPELL, (byte) id);
        this.entityData.set(DATA_CAST_TICKS, Math.max(0, ticks));
    }

    /** TNL1246 旧的 tnl$setCharging 已删除（它只写 DATA_CHARGING；起手统一走 setSpell）。*/
    /** TNL1161 正在施放混沌和弦时为 true；客户端据此摆和弦姿势 */
    public boolean tnl$isChordCasting() {
        return this.tnl$spell() == 3;      // TNL1169 derived
    }

    /** TNL1248 旧的 setChordCasting 已删除（它只写 DATA_CHORD；姿势改由技能上报）。*/
    /** TNL1108 保持和弦姿势一段时间的那对方法也已随旧标志一起清理 */




    

    // ==================== TNL1293 GeckoLib 动画（模型/动画全部读文件） ====================
    // 渲染换成 GeoEntityRenderer 之后，姿势不再写在 Java 里，而是：
    // 实体上报"当前姿势字节" -> 这里按字节挑一个动画名 -> GeckoLib 读
    // assets/tinkersnewlife/animations/ktulu_momo.animation.json 播放。
    private final software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache tnl$animCache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    @Override
    public void registerControllers(
            software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new software.bernie.geckolib.core.animation.AnimationController<>(
                this, "pose", 2, this::tnl$pickPoseAnimation));
        controllers.add(new software.bernie.geckolib.core.animation.AnimationController<KtuluMomo>(this,"bow_arms",1,state -> {
            if (!bowPose() || actionClip()!=null) return software.bernie.geckolib.core.object.PlayState.STOP;
            long since = level().getGameTime()-entityData.get(LAST_BOW_SHOT);
            if (since >= 0 && since < 5) return state.setAndContinue(software.bernie.geckolib.core.animation.RawAnimation.begin().thenPlay("bow_release"));
            return state.setAndContinue(software.bernie.geckolib.core.animation.RawAnimation.begin().thenPlay("bow_draw").thenLoop("bow_aim"));
        }));
    }

    private String actionClip() {
        if (deathFieldAge() > 0 || deathTime > 0 || isDeadOrDying()) return Math.max(deathFieldAge(),deathTime) < 24 ? "death_enter" : "death_hold";
        if (visualPhase() >= 2 && phaseAge(0) < (visualPhase()==2 ? 20 : 33)) return visualPhase()==2 ? "phase2_awaken" : "phase3_awaken";
        if (tnl$spell()==7) { int left=tnl$castTicks(); return left>280 ? "star_dream_enter" : left>100 ? "star_dream_loop" : "star_dream_release"; }
        if (tnl$animPose()==4) return null;
        if (level().getGameTime()-entityData.get(SUMMON_AT)<11) return "shadow_summon";
        if (tnl$animPose()!=0 || tnl$isBusy()) return null;
        int flight=entityData.get(FLIGHT_POSE);
        if(flight!=0) return flight==2 ? "flight_windup" : flight==3 ? "flight_charge" : "flight_loop";
        if(level().getGameTime()-entityData.get(MELEE_AT)<10) return getMainHandItem().isEmpty()?"melee_unarmed":"melee_order";
        return null;
    }

    private boolean bowPose() { return tnl$animPose()==0 && !tnl$isBusy() && !tnl$isDead() && getMainHandItem().is(com.mofengbaizhi.tinkersnewlife.content.ModItems.STARFALL_LAMENT.get()); }
    private String movementClip() {
        if (isNoGravity() && visualPhase()==3) return bowPose() ? "flight_bow_legs" : "flight_loop";
        double dx=getX()-xo,dz=getZ()-zo;
        if(dx*dx+dz*dz<.000025) return null;
        if(!bowPose()) return entityData.get(RUN_GAIT) ? "run" : "walk_refined";
        double a=Math.toRadians(yBodyRot), forward=-dx*Math.sin(a)+dz*Math.cos(a),left=dx*Math.cos(a)+dz*Math.sin(a);
        return forward < -Math.abs(left) ? "backstep" : left>=0 ? "strafe_left" : "strafe_right";
    }

    /** 姿势字节 -> 动画名（顺序与 MomoPose 枚举一致） */
    private software.bernie.geckolib.core.object.PlayState tnl$pickPoseAnimation(
            software.bernie.geckolib.core.animation.AnimationState<KtuluMomo> state) {
        String name = actionClip();
        if (name == null) name = switch (this.tnl$animPose()) {
            case 1 -> "blink";
            case 2 -> "resonance";
            case 3 -> "chord";
            case 4 -> "hurt";
            case 5 -> "requiem_loop";      // TNL1298 美术把绝响拆成 enter/loop/exit
            case 9 -> "requiem_enter";
            case 10 -> "requiem_exit";
            case 6 -> "kick";
            case 7 -> "chord_wave";
            case 8 -> "run";
            case 11 -> "star_dream_loop";
            // TNL1300 用户："帮我改进" —— 待机就站着不动：
            // 有速度 ⇒ walk（走路循环）；几乎不动 ⇒ 不播动画（静止站姿）
            default -> movementClip();
        };
        if (name == null) {
            return software.bernie.geckolib.core.object.PlayState.STOP;
        }
        return state.setAndContinue(
                software.bernie.geckolib.core.animation.RawAnimation.begin().thenPlay(name));
    }

    @Override
    public software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.tnl$animCache;
    }

    @Override
    public double getTick(Object entity) {
        return this.tickCount;
    }
}
