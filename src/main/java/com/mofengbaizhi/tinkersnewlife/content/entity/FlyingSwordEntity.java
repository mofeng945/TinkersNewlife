package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFollowUp;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordTargets;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.content.modifier.DemonSwordModifier;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import com.mofengbaizhi.tinkersnewlife.content.modifier.RighteousSwordModifier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class FlyingSwordEntity extends Projectile {
    /** Keeps automated sword damage out of the owner's deliberate attack marks. */
    public static final ThreadLocal<Boolean> DEALING_DAMAGE = ThreadLocal.withInitial(() -> false);

    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<ItemStack> ITEM_STACK =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> APPEARANCE =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> HIT_COUNT =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> IS_CHASE_MODE =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> TARGET_UUID =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FOLLOW_UP_OWNER =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PHANTOM_INDEX =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FORMATION_COUNT =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> EXPLOSIVE =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions BURST_GLOW = new DustParticleOptions(new Vector3f(1F, .04F, .08F), 1.25F);
    private static final double BURST_RADIUS = 3;
    private static final float BURST_CHANCE = .08F;
    private static final EntityDataAccessor<Boolean> FOLLOW_UP_WAITING =
            SynchedEntityData.defineId(FlyingSwordEntity.class, EntityDataSerializers.BOOLEAN);

    private boolean returning = false;
    private Vec3 startPos;
    private int hitCount = 0;
    private Consumer<Integer> returnCallback;
    private Vector3f trailColor;

    // 新增：存储发射时的方向（用于普通模式固定朝向）
    private Vec3 launchDirection;
    private static final int HAND_LAUNCH_TICKS = 7;
    private int handLaunchAge = HAND_LAUNCH_TICKS;
    private float handLaunchYaw;
    private int handLaunchSide;
    private Vec3 handLaunchOffset = Vec3.ZERO;
    private Vec3 handLaunchVelocity = Vec3.ZERO;

    private LivingEntity target;
    private static final int MAX_ATTACKS = 20;
    private int ticksSinceLastAttack = 0;
    private static final int ATTACK_INTERVAL = 10;
    private int chaseTicks = 0;
    private static final int MAX_CHASE_TICKS = 300;
    private static final double MAX_CHASE_DISTANCE = 40.0;
    /** 命中后尝试换目标的搜索半径（格）：该范围内没有其他敌人则继续攻击原目标 */
    private static final double RETARGET_RANGE = 16.0;
    /** 返航已持续的 tick 数（主人跑太快追不上时兜底收剑） */
    private int returnTicks = 0;
    private static final int MAX_RETURN_TICKS = 400;

    /**
     * 制导器：弦长制导 / 末端游戏 / 直线冲刺三态统一（见 {@link SwordGuidance}）。
     * 追击时以目标为制导目标，返航时以主人眼睛位置为制导目标。
     */
    private final SwordGuidance guidance = new SwordGuidance(SwordGuidance.Config.sword());

    public FlyingSwordEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        initTrailColor();
    }

    public FlyingSwordEntity(Level level, Player owner, float damage, ItemStack stack) {
        super(ModEntities.FLYING_SWORD.get(), level);
        this.setOwner(owner);
        this.setDamage(damage);
        this.setItemStack(stack);
        this.entityData.set(APPEARANCE, FlyingSwordItem.chooseAppearance(stack, random));
        this.setPos(owner.getX(), owner.getEyeY() - 0.2, owner.getZ());
        this.startPos = this.position();
        this.setHitCount(0);
        this.setChaseMode(false);
        this.setTargetUUID("");
        initTrailColor();
    }

    private void initTrailColor() {
        int hash = Math.abs(this.getUUID().hashCode());
        float r = ((hash >> 16) & 0xFF) / 255.0f * 0.8f + 0.2f;
        float g = ((hash >> 8) & 0xFF) / 255.0f * 0.8f + 0.2f;
        float b = (hash & 0xFF) / 255.0f * 0.8f + 0.2f;
        this.trailColor = new Vector3f(r, g, b);
    }

    @Override
    protected void defineSynchedData() {
        this.getEntityData().define(DAMAGE, 0f);
        this.getEntityData().define(ITEM_STACK, ItemStack.EMPTY);
        this.getEntityData().define(APPEARANCE, ItemStack.EMPTY);
        this.getEntityData().define(HIT_COUNT, 0);
        this.getEntityData().define(IS_CHASE_MODE, false);
        this.getEntityData().define(TARGET_UUID, "");
        this.getEntityData().define(FOLLOW_UP_OWNER, "");
        this.getEntityData().define(FOLLOW_UP_WAITING, false);
        this.getEntityData().define(EXPLOSIVE, false);
        this.getEntityData().define(PHANTOM_INDEX, 0);
        this.getEntityData().define(FORMATION_COUNT, 2);
    }

    public void setDamage(float damage) { this.getEntityData().set(DAMAGE, damage); }
    public float getDamage() { return this.getEntityData().get(DAMAGE); }
    public void setItemStack(ItemStack stack) { this.getEntityData().set(ITEM_STACK, FlyingSwordItem.projectileStack(stack)); }
    public ItemStack getItemStack() { return this.getEntityData().get(ITEM_STACK); }
    public ItemStack getAppearance() { return this.entityData.get(APPEARANCE); }
    public void setHitCount(int count) { this.getEntityData().set(HIT_COUNT, count); this.hitCount = count; }
    public int getHitCount() { return this.getEntityData().get(HIT_COUNT); }
    public void setChaseMode(boolean chase) { this.getEntityData().set(IS_CHASE_MODE, chase); }
    public boolean isChaseMode() { return this.getEntityData().get(IS_CHASE_MODE); }
    public void setTargetUUID(String uuid) { this.getEntityData().set(TARGET_UUID, uuid); }
    public String getTargetUUID() { return this.getEntityData().get(TARGET_UUID); }
    public void setReturnCallback(Consumer<Integer> callback) { this.returnCallback = callback; }

    public boolean isFollowUp() { return !this.getEntityData().get(FOLLOW_UP_OWNER).isEmpty(); }

    public boolean isFollowUpFor(Player player) {
        return player.getUUID().toString().equals(this.getEntityData().get(FOLLOW_UP_OWNER));
    }

    public int getPhantomIndex() { return this.getEntityData().get(PHANTOM_INDEX); }
    public int getFormationCount() { return this.getEntityData().get(FORMATION_COUNT); }

    public void setFollowUpFormation(int phantom, int count) {
        this.getEntityData().set(PHANTOM_INDEX, Math.max(0, Math.min(FlyingSwordFormation.MAX_LEVEL - 1, phantom)));
        this.getEntityData().set(FORMATION_COUNT, Math.max(2, Math.min(FlyingSwordFormation.MAX_LEVEL + 1, count)));
    }

    public void setFollowUpTarget(LivingEntity target) {
        if (getOwner() == null) return;
        this.getEntityData().set(FOLLOW_UP_OWNER, getOwner().getUUID().toString());
        setTargetUUID(target.getUUID().toString());
        setChaseMode(true);
        guidance.reset();
    }

    // 新增方法
    public void setLaunchDirection(Vec3 dir) { this.launchDirection = dir; }
    public Vec3 getLaunchDirection() { return this.launchDirection; }

    public void beginHandLaunch(Player player, InteractionHand hand) {
        boolean equippedOnBack = !FlyingSwordCuriosHandler.equippedSwordOf(player).isEmpty()
                && !FlyingSwordFlight.isActive(player);
        int count = FlyingSwordFormation.heldCount(player) + (equippedOnBack ? 1 : 0);
        int index = FlyingSwordFormation.heldIndex(player, hand, equippedOnBack);
        var arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        handLaunchSide = arm == HumanoidArm.RIGHT ? -1 : 1;
        handLaunchYaw = FlyingSwordFlight.isActive(player) ? player.getYHeadRot() : player.yBodyRot;
        handLaunchOffset = FlyingSwordFormation.offset(index, count, level().getGameTime());
        handLaunchVelocity = getDeltaMovement();
        handLaunchAge = 0;
        setPos(player.position().add(FlyingSwordFormation.worldOffset(handLaunchOffset, handLaunchYaw)));
        setDeltaMovement(Vec3.ZERO);
    }

    private void tickHandLaunch(LivingEntity owner) {
        int age = ++handLaunchAge;
        double progress = (double) age / HAND_LAUNCH_TICKS;
        Vec3 sideBack = new Vec3(handLaunchSide * 1.35, owner.getEyeHeight() + .10, -.75);
        Vec3 sideFront = new Vec3(handLaunchSide * 1.30, owner.getEyeHeight() + .07, .75);
        Vec3 front = new Vec3(0, owner.getEyeHeight() - .20, .65);
        Vec3 nearBack = handLaunchOffset.lerp(sideBack, progress);
        Vec3 side = sideBack.lerp(sideFront, progress);
        Vec3 nearFront = sideFront.lerp(front, progress);
        Vec3 offset = nearBack.lerp(side, progress).lerp(side.lerp(nearFront, progress), progress);
        Vec3 next = owner.position().add(FlyingSwordFormation.worldOffset(offset, handLaunchYaw));
        if (level().clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
            handLaunchAge = HAND_LAUNCH_TICKS;
            startReturn();
            return;
        }
        Vec3 motion = next.subtract(position());
        setPos(next);
        if (age == HAND_LAUNCH_TICKS) {
            startPos = owner.getEyePosition().subtract(0, .2, 0);
            setDeltaMovement(handLaunchVelocity);
        } else {
            setDeltaMovement(motion);
        }
    }

    /** 拖尾配色（客户端流光拖尾用，与粒子同色系） */
    public Vector3f getTrailColor() { return this.trailColor; }

    public boolean isExplosive() { return getEntityData().get(EXPLOSIVE); }

    public boolean rollSwordBurst(ItemStack source) {
        boolean explosive = ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(source), Modifiers.SWORD_BURST.getId()) > 0
                && random.nextFloat() < BURST_CHANCE;
        getEntityData().set(EXPLOSIVE, explosive);
        return explosive;
    }

    public void findAndSetTarget() {
        if (this.level().isClientSide) return;
        Player owner = this.getOwner() instanceof Player player ? player : null;
        if (owner == null) return;

        double searchRange = 32.0;
        AABB searchBox = new AABB(
                owner.getX() - searchRange, owner.getY() - searchRange, owner.getZ() - searchRange,
                owner.getX() + searchRange, owner.getY() + searchRange, owner.getZ() + searchRange
        );

        List<LivingEntity> enemies = this.level().getEntitiesOfClass(LivingEntity.class, searchBox,
                e -> FlyingSwordTargets.canPursue(owner, e));

        if (enemies.isEmpty()) {
            this.target = null;
            this.setTargetUUID("");
            this.guidance.reset();
            return;
        }
        enemies.sort(Comparator.comparingDouble(e -> e.distanceTo(owner)));
        this.target = enemies.get(0);
        this.setTargetUUID(this.target.getUUID().toString());
        this.guidance.reset();   // 新目标 → 制导状态重置
    }

    private boolean isOwnedBy(LivingEntity target, LivingEntity owner) {
        // ⭐ 走统一的同队判定：式神/傀儡/咒灵释放体/雇佣墨默/同心戒同伴都算"自己人"。
        //    ⚠ 原来这里只看 TamableAnimal#getOwnerUUID()，而式神从没 setOwnerUUID ⇒ 恒 null
        //    ⇒ 自家飞剑会把**自家已调伏式神**当敌人打 ✗（见备忘录 §639f）。
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp
                && com.mofengbaizhi.tinkersnewlife.content.entity.PuppetUtil.isAllyOf(target, sp)) {
            return true;
        }
        if (target instanceof TamableAnimal tameable) {
            return owner.getUUID().equals(tameable.getOwnerUUID());
        }
        return false;
    }

    @Nullable
    private LivingEntity getTarget() {
        String uuidStr = this.getTargetUUID();
        if (uuidStr == null || uuidStr.isEmpty()) return null;
        try {
            UUID uuid = UUID.fromString(uuidStr);
            // ⭐ 服务端用 ServerLevel.getEntity(UUID) 直接查找（O(1)），避免每 tick 64 格全实体扫描。
            // 该方法仅在服务端存在，调用方 tick() 已通过 isClientSide 早退保证在服务端执行。
            if (this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                Entity entity = serverLevel.getEntity(uuid);
                if (entity instanceof LivingEntity living && living.isAlive()) {
                    return living;
                }
            }
        } catch (IllegalArgumentException ignored) {}
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && isExplosive()) {
            level().addParticle(BURST_GLOW, getX(), getY() + getBbHeight() * .5, getZ(), 0, 0, 0);
        }

        if (this.level().isClientSide) {
            return;   // 客户端只负责渲染（流光拖尾在 FlyingSwordTrailRenderer 里绘制）
        }

        if (this.getOwner() == null || !this.getOwner().isAlive()) {
            this.discard();
            return;
        }

        LivingEntity owner = (LivingEntity) this.getOwner();

        if (handLaunchAge < HAND_LAUNCH_TICKS) {
            tickHandLaunch(owner);
        } else if (isFollowUp()) {
            if (!(owner instanceof Player player)
                    || !FlyingSwordFollowUp.canContinue(player, getItemStack(), getPhantomIndex())) {
                discard();
                return;
            }
            if (returning) tickNormalMode(owner);
            else tickFollowUp(player);
        } else if (isChaseMode() && !returning) {
            if (FlyingSwordItem.getMode(getItemStack()) == 1) tickChaseMode(owner);
            else startReturn();
        } else {
            tickNormalMode(owner);
        }
    }

    public void beginFollowUp() {
        chaseTicks = 0;
        getEntityData().set(FOLLOW_UP_WAITING, true);
    }

    public boolean isFollowUpWaiting() { return getEntityData().get(FOLLOW_UP_WAITING); }

    private void tickFollowUp(Player owner) {
        chaseTicks++;
        LivingEntity target = getTarget();
        int launchAge = chaseTicks - FlyingSwordFollowUp.departureTick(getPhantomIndex());
        getEntityData().set(FOLLOW_UP_WAITING, launchAge <= 0);
        if (hitCount > 0 || launchAge > 60 || distanceTo(owner) > MAX_CHASE_DISTANCE
                || target == null || !target.isAttackable() || isOwnedBy(target, owner)
                || owner.isAlliedTo(target)
                || (target instanceof Player other && !owner.canHarmPlayer(other))) {
            startReturn();
            return;
        }
        if (launchAge <= 11) {
            Vec3 backward = getLaunchDirection();
            if (backward == null || backward.lengthSqr() < 1e-8) {
                double yaw = Math.toRadians(owner.yBodyRot);
                backward = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
                setLaunchDirection(backward);
            }
            Vec3 next = FlyingSwordFollowUp.launchPosition(owner, backward, Math.max(0, chaseTicks),
                    getPhantomIndex(), getFormationCount());
            setDeltaMovement(next.subtract(position()));
            setPos(next);
            guidance.reset();
            return;
        }
        Vec3 targetPos = target.getBoundingBox().getCenter();
        Vec3 velocity = guidance.guide(position(), getDeltaMovement(), targetPos);
        Vec3 safeVelocity = FlyingSwordFollowUp.avoidOwner(owner, position(), velocity);
        boolean contact = guidance.hitTest(position(), targetPos, hitRadiusFor(target));
        if (safeVelocity != velocity) {
            // The swept contact belongs to the already completed, body-safe segment.
            guidance.reset();
        }
        setDeltaMovement(safeVelocity);
        setPos(position().add(safeVelocity));
        if (contact) {
            // A melee hit has just given the target hurt resistance. Only the extra strike bypasses it.
            int previousInvulnerability = target.invulnerableTime;
            target.invulnerableTime = 0;
            try {
                attackEntity(owner, target);
            } finally {
                target.invulnerableTime = Math.max(previousInvulnerability, target.invulnerableTime);
                startReturn();
            }
        }
    }

    private void tickNormalMode(LivingEntity owner) {
        if (this.returning) {
            returnTicks++;
            Vec3 ownerPos = owner.getEyePosition().subtract(0, 0.2, 0);
            double distance = this.position().distanceTo(ownerPos);
            // 回到主人身边收剑；或追太久仍追不上（主人高速移动）兜底收剑，避免无限期留在场上
            if (distance < 1.0 || returnTicks > MAX_RETURN_TICKS) {
                if (this.returnCallback != null && this.hitCount < MAX_ATTACKS) {
                    this.returnCallback.accept(this.hitCount);
                }
                this.discard();
                return;
            }
            // 返航同样走制导：先掉头（受横向加速度限制，不会瞬间折返），再加速飞回主人
            Vec3 velocity = this.guidance.guide(this.position(), this.getDeltaMovement(), ownerPos);
            this.setDeltaMovement(velocity);
            this.setPos(this.position().add(velocity));
            return;
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.position().add(motion));

        if (this.startPos != null && this.distanceToSqr(this.startPos) >= 100.0) {
            this.returning = true;
            return;
        }

        attackNearbyEntities(owner);
        if (isRemoved()) return;
        if (this.hitCount > 0) {
            startReturn();
            return;
        }

        if (!this.level().getBlockState(this.blockPosition()).isAir()) {
            this.returning = true;
            return;
        }

        if (this.position().y < -64 || this.distanceTo(owner) > 64) {
            this.discard();
        }
    }

    private void tickChaseMode(LivingEntity owner) {
        chaseTicks++;

        // 追太久 / 离主人太远 → 返航（原先直接 discard：玩家看到的就是「飞很远然后凭空消失」）
        if (chaseTicks > MAX_CHASE_TICKS || this.distanceTo(owner) > MAX_CHASE_DISTANCE) {
            startReturn();
            return;
        }

        LivingEntity target = getTarget();
        if (!(owner instanceof Player player) || target == null || !FlyingSwordTargets.canPursue(player, target)) {
            findAndSetTarget();
            target = getTarget();
            if (target == null) {
                startReturn();
                return;
            }
        }

        if (this.hitCount >= MAX_ATTACKS) {
            startReturn();
            return;
        }

        double distToTarget = this.distanceTo(target);
        if (distToTarget > 64) {
            startReturn();
            return;
        }

        Vec3 targetPos = target.position().add(0, target.getBbHeight() * 0.5, 0);

        // ⭐ 命中判定：制导内部做「上一 tick 位置 → 当前位置」线段扫掠，高速穿过目标也不会漏判
        //    （原先 10 tick 才查一次包围盒，速度 1 格/tick 时隔 10 格才查一次 → 穿过去再掉头绕圈）
        boolean contact = this.guidance.hitTest(this.position(), targetPos, hitRadiusFor(target));

        // ⭐ 制导：弦长制导（画扇落点在目标）/ 末端游戏 / 直线冲刺，见 SwordGuidance
        Vec3 velocity = this.guidance.guide(this.position(), this.getDeltaMovement(), targetPos);
        this.setDeltaMovement(velocity);
        this.setPos(this.position().add(velocity));

        ticksSinceLastAttack++;
        if (contact && ticksSinceLastAttack >= ATTACK_INTERVAL) {
            ticksSinceLastAttack = 0;
            attackEntity(owner, target);
            // 命中后重置制导状态（与算法用法一致）：换目标/继续追击都从新状态起算
            this.guidance.reset();
        }

        if (!target.isAlive() && getTarget() == null) {
            startReturn();
        }
    }

    /** 命中判定半径：以目标体型放大（大体积生物不容易漏判） */
    private double hitRadiusFor(LivingEntity target) {
        return Math.max(this.guidance.config().hitRadius, target.getBbWidth() * 0.6);
    }

    /** 转入返航：先掉头飞回主人身边再收剑（不再原地 discard 凭空消失） */
    private void startReturn() {
        getEntityData().set(FOLLOW_UP_WAITING, false);
        if (this.returning) return;
        this.returning = true;
        this.returnTicks = 0;
        this.guidance.reset();
        this.setChaseMode(false);   // 同步给客户端：轨迹立即切回「飞回主人」
    }

    private void attackNearbyEntities(LivingEntity owner) {
        AABB searchBox = this.getBoundingBox().inflate(0.5);
        for (Entity target : this.level().getEntities(this, searchBox,
                e -> e instanceof LivingEntity && e != owner && e.isAlive())) {
            if (this.getBoundingBox().intersects(target.getBoundingBox())) {
                if (target instanceof LivingEntity living) {
                    if (!(owner instanceof Player player) || !FlyingSwordTargets.canAttack(player, living)) continue;
                    attackEntity(owner, living);
                    break;
                }
            }
        }
    }

    private boolean detonate(Player owner, LivingEntity target) {
        if (!(level() instanceof ServerLevel server) || !FlyingSwordTargets.canAttack(owner, target)) return false;
        getEntityData().set(EXPLOSIVE, false);
        ItemStack source = DemonSwordModifier.findProjectileSource(owner, getItemStack());
        var tool = ToolHelper.getToolStack(source);
        if (ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_BURST.getId()) <= 0 || tool.isBroken()) return false;

        int maxDurability = tool.getStats().getInt(ToolStats.DURABILITY);
        int cost = (int) Math.ceil(maxDurability * .05);
        int souls = DemonSwordModifier.drainSouls(tool);
        tool.setDamage(Math.min(maxDurability, tool.getDamage() + cost));
        tool.updateStack(source);

        Vec3 center = target.position().add(0, target.getBbHeight() * .5, 0);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        server.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1F, 1F);
        var damage = damageSources().explosion(this, owner);
        float strength = maxDurability * .01F + souls * .5F;
        boolean previousSwordDamage = DEALING_DAMAGE.get();
        DEALING_DAMAGE.set(true);
        try {
            target.hurt(damage, strength);
            var area = new AABB(center, center).inflate(BURST_RADIUS);
            for (var victim : server.getEntitiesOfClass(LivingEntity.class, area,
                    living -> living != target && FlyingSwordTargets.canAttack(owner, living))) {
                double distance = victim.getBoundingBox().getCenter().distanceTo(center);
                if (distance < BURST_RADIUS && victim.hasLineOfSight(target)) {
                    victim.hurt(damage, strength * (float) (1 - distance / BURST_RADIUS));
                }
            }
        } finally {
            DEALING_DAMAGE.set(previousSwordDamage);
            discard();
        }
        return true;
    }

    private void attackEntity(LivingEntity owner, LivingEntity target) {
        if (target instanceof Player player && RighteousSwordModifier.tryBlock(player, this)) {
            startReturn();
            return;
        }
        if (isExplosive() && owner instanceof Player player && detonate(player, target)) return;
        float damage = this.getDamage();
        DamageSource source = this.damageSources().playerAttack((Player) owner);
        boolean previousSwordDamage = DEALING_DAMAGE.get();
        DEALING_DAMAGE.set(true);
        try {
            boolean alive = target.isAlive();
            if (target.hurt(source, damage) && alive && target.isDeadOrDying() && owner instanceof Player player) {
                ItemStack sword = DemonSwordModifier.creditProjectileKill(player, getItemStack());
                if (!sword.isEmpty()) setItemStack(sword);
            }
        } finally {
            DEALING_DAMAGE.set(previousSwordDamage);
        }
        target.invulnerableTime = 0;
        this.hitCount++;
        this.setHitCount(this.hitCount);

        // ⭐ 追击模式：每次命中后尝试转移攻击其他目标
        // （16 格内还有别的敌人就换目标，没有则继续攻击当前目标）
        if (this.isChaseMode() && !this.isFollowUp()) {
            retargetAfterAttack(owner, target);
        }

        if (this.hitCount >= MAX_ATTACKS) {
            this.discard();
            return;
        }

        if (this.level() instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                    10, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /**
     * 命中一次后尝试转移目标：以自身为中心 {@link #RETARGET_RANGE} 格内寻找**除当前目标以外**的敌人，
     * 找到就切换过去；找不到则什么都不做（继续攻击当前目标）。
     */
    private void retargetAfterAttack(LivingEntity owner, LivingEntity current) {
        AABB box = this.getBoundingBox().inflate(RETARGET_RANGE);
        List<LivingEntity> others = this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != current && owner instanceof Player player && FlyingSwordTargets.canPursue(player, e));
        if (others.isEmpty()) return;   // 16 格内没有其他目标 → 继续攻击原目标
        others.sort(Comparator.comparingDouble(this::distanceToSqr));
        LivingEntity next = others.get(0);
        this.target = next;
        this.setTargetUUID(next.getUUID().toString());
        this.guidance.reset();   // 换目标 → 制导状态重置（从新目标的几何关系重新起算）
    }

    // 注：旧的「拖尾粒子」方法已删除（§611）——现在拖尾由客户端的「流光拖尾」
    // FlyingSwordTrailRenderer（动态条带 + 自定义流光着色器）承担，那条粒子路径早在停用后就没人调用了。
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    // ==================== 持久化（飞剑在区块卸载/服务器重启后恢复） ====================

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        getEntityData().set(EXPLOSIVE, tag.getBoolean("SwordBurst"));
        this.entityData.set(APPEARANCE, ItemStack.of(tag.getCompound("SwordAppearance")));
        if (tag.contains("HandLaunchAge")) {
            handLaunchAge = tag.getInt("HandLaunchAge");
            handLaunchYaw = tag.getFloat("HandLaunchYaw");
            handLaunchSide = tag.getInt("HandLaunchSide");
            handLaunchOffset = new Vec3(tag.getDouble("HandLaunchX"), tag.getDouble("HandLaunchY"), tag.getDouble("HandLaunchZ"));
            handLaunchVelocity = new Vec3(tag.getDouble("HandLaunchVx"), tag.getDouble("HandLaunchVy"), tag.getDouble("HandLaunchVz"));
        }
        this.setDamage(tag.getFloat("FlyingDamage"));
        if (tag.contains("FlyingItem")) {
            this.setItemStack(ItemStack.of(tag.getCompound("FlyingItem")));
        }
        this.setHitCount(tag.getInt("FlyingHitCount"));
        this.setChaseMode(tag.getBoolean("FlyingChaseMode"));
        this.setFollowUpFormation(tag.getInt("FlyingPhantomIndex"),
                tag.contains("FlyingFormationCount") ? tag.getInt("FlyingFormationCount") : 2);
        this.returning = tag.getBoolean("FlyingReturning");
        this.chaseTicks = Math.max(0, tag.getInt("FlyingChaseAge"));
        this.returnTicks = Math.max(0, tag.getInt("FlyingReturnAge"));
        this.getEntityData().set(FOLLOW_UP_OWNER, tag.getString("FlyingFollowUpOwner"));
        if (isFollowUp()) {
            this.returning = tag.getBoolean("FlyingFollowUpReturning") || this.hitCount > 0;
            this.chaseTicks = tag.getInt("FlyingFollowUpAge");
            this.getEntityData().set(FOLLOW_UP_WAITING, !returning && chaseTicks <= FlyingSwordFollowUp.departureTick(getPhantomIndex()));
            this.returnTicks = tag.getInt("FlyingFollowUpReturnAge");
        }
        if (tag.contains("FlyingTargetUUID")) {
            this.setTargetUUID(tag.getString("FlyingTargetUUID"));
        }
        if (tag.contains("FlyingLaunchDir")) {
            var dirTag = tag.getList("FlyingLaunchDir", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (dirTag.size() == 3) {
                this.launchDirection = new Vec3(dirTag.getDouble(0), dirTag.getDouble(1), dirTag.getDouble(2));
            }
        }
        if (tag.contains("FlyingStartPos")) {
            var posTag = tag.getList("FlyingStartPos", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (posTag.size() == 3) {
                this.startPos = new Vec3(posTag.getDouble(0), posTag.getDouble(1), posTag.getDouble(2));
            }
        }
        // 制导状态：转轴（防止读档后转向轴符号翻转）+ 直线模式滞后标志 + 模式
        if (tag.contains("FlyingGuideAxis")) {
            var axisTag = tag.getList("FlyingGuideAxis", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (axisTag.size() == 3) {
                this.guidance.setLastAxis(new Vec3(axisTag.getDouble(0), axisTag.getDouble(1), axisTag.getDouble(2)));
            }
        }
        this.guidance.setInStraightMode(tag.getBoolean("FlyingGuideStraight"));
        this.guidance.setMode(SwordGuidance.Mode.values()[
                Math.max(0, Math.min(SwordGuidance.Mode.values().length - 1, tag.getInt("FlyingGuideMode")))]);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isExplosive()) tag.putBoolean("SwordBurst", true);
        if (!getAppearance().isEmpty()) tag.put("SwordAppearance", getAppearance().save(new CompoundTag()));
        tag.putFloat("FlyingDamage", this.getDamage());
        if (!this.getItemStack().isEmpty()) {
            tag.put("FlyingItem", this.getItemStack().save(new CompoundTag()));
        }
        tag.putInt("FlyingHitCount", this.getHitCount());
        tag.putBoolean("FlyingChaseMode", this.isChaseMode());
        tag.putBoolean("FlyingReturning", this.returning);
        tag.putInt("FlyingChaseAge", this.chaseTicks);
        tag.putInt("FlyingReturnAge", this.returnTicks);
        if (isFollowUp()) {
            tag.putString("FlyingFollowUpOwner", this.getEntityData().get(FOLLOW_UP_OWNER));
            tag.putBoolean("FlyingFollowUpReturning", this.returning);
            tag.putInt("FlyingFollowUpAge", this.chaseTicks);
            tag.putInt("FlyingFollowUpReturnAge", this.returnTicks);
            tag.putInt("FlyingPhantomIndex", getPhantomIndex());
            tag.putInt("FlyingFormationCount", getFormationCount());
        }
        if (!this.getTargetUUID().isEmpty()) {
            tag.putString("FlyingTargetUUID", this.getTargetUUID());
        }
        if (handLaunchAge < HAND_LAUNCH_TICKS) {
            tag.putInt("HandLaunchAge", handLaunchAge);
            tag.putFloat("HandLaunchYaw", handLaunchYaw);
            tag.putInt("HandLaunchSide", handLaunchSide);
            tag.putDouble("HandLaunchX", handLaunchOffset.x);
            tag.putDouble("HandLaunchY", handLaunchOffset.y);
            tag.putDouble("HandLaunchZ", handLaunchOffset.z);
            tag.putDouble("HandLaunchVx", handLaunchVelocity.x);
            tag.putDouble("HandLaunchVy", handLaunchVelocity.y);
            tag.putDouble("HandLaunchVz", handLaunchVelocity.z);
        }
        if (this.launchDirection != null) {
            var dirTag = new net.minecraft.nbt.ListTag();
            dirTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.launchDirection.x));
            dirTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.launchDirection.y));
            dirTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.launchDirection.z));
            tag.put("FlyingLaunchDir", dirTag);
        }
        if (this.startPos != null) {
            var posTag = new net.minecraft.nbt.ListTag();
            posTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.startPos.x));
            posTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.startPos.y));
            posTag.add(net.minecraft.nbt.DoubleTag.valueOf(this.startPos.z));
            tag.put("FlyingStartPos", posTag);
        }
        // 制导状态
        Vec3 axis = this.guidance.getLastAxis();
        if (axis != null && axis.lengthSqr() > 1.0E-8) {
            var axisTag = new net.minecraft.nbt.ListTag();
            axisTag.add(net.minecraft.nbt.DoubleTag.valueOf(axis.x));
            axisTag.add(net.minecraft.nbt.DoubleTag.valueOf(axis.y));
            axisTag.add(net.minecraft.nbt.DoubleTag.valueOf(axis.z));
            tag.put("FlyingGuideAxis", axisTag);
        }
        tag.putBoolean("FlyingGuideStraight", this.guidance.isInStraightMode());
        tag.putInt("FlyingGuideMode", this.guidance.mode().ordinal());
    }
}
