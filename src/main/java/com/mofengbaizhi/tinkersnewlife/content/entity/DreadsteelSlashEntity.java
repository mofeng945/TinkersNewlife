package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class DreadsteelSlashEntity extends Projectile {

    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> OWNER_UUID_STR =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PIERCING_LEVEL =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SLASH_WIDTH =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BLADE_ANGLE =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SWING_SLASH =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> BASE_ANGLE =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SLASH_SPEED =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> WEAKNESS_DURATION =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BLINDNESS_DURATION =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WITHER_DURATION =
            SynchedEntityData.defineId(DreadsteelSlashEntity.class, EntityDataSerializers.INT);

    /** §826 刀光颜色：用本模组「悚怖钢」自己的配色 ✓（`assets/tinkersnewlife/mantle/colors.json` 里的 dreadsteel ✓ 改这一个常量即可） */
    private static final int SLASH_TINT = 0xFF55FF;
    /** 每道弧光的寿命（tick ✓ 与唐横刀一致） */
    private static final int ARC_LIFE_TICKS = 5;
    /** 每几 tick 挥出一道弧光 ✓（2 ⇒ 剑气飞过时留下一串 ✓ 不糊） */
    public static final int SWING_LIFETIME = 40;
    private float trailPitch, trailYaw, trailRoll;

    private int life = 0;
    private int arcPulse = 0;
    private boolean trailSeeded = false;
    private final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>();
    private final net.minecraft.core.BlockPos.MutableBlockPos groundProbe = new net.minecraft.core.BlockPos.MutableBlockPos();
    private int maxLife = 120;
    private double travelled;
    private final Set<UUID> hitEntities = new HashSet<>();
    private static final double SWING_MAX_RANGE = 32.0;

    public DreadsteelSlashEntity(EntityType<? extends Projectile> entityType, Level level) {
        super(entityType, level);
    }

    public DreadsteelSlashEntity(Level level, LivingEntity owner, float damage, int piercing,
                                 float width, float speed, int weaknessDur, int blindnessDur, int witherDur, float bladeAngle) {
        super(ModEntities.DREADSTEEL_SLASH.get(), level);
        this.setOwner(owner);
        this.setDamage(damage);
        this.setPiercingLevel(piercing);
        this.setSlashWidth(width);
        this.setSlashSpeed(speed);
        this.setWeaknessDuration(weaknessDur);
        this.setBlindnessDuration(blindnessDur);
        this.setWitherDuration(witherDur);

        Vec3 lookVec = owner.getLookAngle().normalize();
        double x = owner.getX() + lookVec.x * 1.5;
        double y = owner.getY() + owner.getEyeHeight() - 0.2;
        double z = owner.getZ() + lookVec.z * 1.5;
        this.setPos(x, y, z);
        this.setDeltaMovement(lookVec.scale(speed));
        this.setBladeAngle(bladeAngle);
        this.getEntityData().set(BLADE_ANGLE, bladeAngle);
        this.setYRot((float)(Math.atan2(lookVec.x, lookVec.z) * 180 / Math.PI));
        this.entityData.set(BASE_ANGLE, 0f);

        float halfWidth = width * 0.9f;
        AABB box = new AABB(
                this.getX() - halfWidth, this.getY() - halfWidth * 0.6, this.getZ() - halfWidth,
                this.getX() + halfWidth, this.getY() + halfWidth * 0.6, this.getZ() + halfWidth
        );
        this.setBoundingBox(box);
    }

    @Override
    protected void defineSynchedData() {
        this.getEntityData().define(DAMAGE, 0f);
        this.getEntityData().define(OWNER_UUID_STR, "");
        this.getEntityData().define(PIERCING_LEVEL, 0);
        this.getEntityData().define(SLASH_WIDTH, 1.0f);
        this.getEntityData().define(BLADE_ANGLE, 0f);
        this.getEntityData().define(SWING_SLASH, false);
        this.getEntityData().define(SLASH_SPEED, 1.0f);
        this.getEntityData().define(BASE_ANGLE, 0f);
        this.getEntityData().define(WEAKNESS_DURATION, 0);
        this.getEntityData().define(BLINDNESS_DURATION, 0);
        this.getEntityData().define(WITHER_DURATION, 0);
    }

    // ==================== Getter/Setter ====================
    public void setDamage(float damage) { this.getEntityData().set(DAMAGE, damage); }
    public float getDamage() { return this.getEntityData().get(DAMAGE); }
    public void setOwnerUUID(UUID uuid) { this.getEntityData().set(OWNER_UUID_STR, uuid != null ? uuid.toString() : ""); }
    @Nullable public UUID getOwnerUUID() {
        String str = this.getEntityData().get(OWNER_UUID_STR);
        if (str == null || str.isEmpty()) return null;
        try { return UUID.fromString(str); } catch (IllegalArgumentException e) { return null; }
    }
    public void setPiercingLevel(int level) { this.getEntityData().set(PIERCING_LEVEL, level); }
    public int getPiercingLevel() { return this.getEntityData().get(PIERCING_LEVEL); }
    public void setSlashWidth(float width) { this.getEntityData().set(SLASH_WIDTH, width); }
    public float getSlashWidth() { return this.getEntityData().get(SLASH_WIDTH); }
    public float bladeAngle() { return this.getEntityData().get(BLADE_ANGLE); }
    public boolean isSwingSlash() { return this.getEntityData().get(SWING_SLASH); }
    public static DreadsteelSlashEntity singleSwing(Level level, LivingEntity attacker, float damage,
            int piercing, float width, int weakness, int blindness, int wither, float angle) {
        var entity = new DreadsteelSlashEntity(ModEntities.DREADSTEEL_SLASH.get(), level);
        entity.setOwner(attacker); entity.setDamage(damage); entity.setPiercingLevel(piercing);
        entity.setSlashWidth(width); entity.setSlashSpeed(1.65f);
        entity.setWeaknessDuration(weakness); entity.setBlindnessDuration(blindness); entity.setWitherDuration(wither);
        entity.setBladeAngle(angle); entity.getEntityData().set(BLADE_ANGLE, angle);
        entity.getEntityData().set(SWING_SLASH, true); entity.maxLife = SWING_LIFETIME;
        var forward = attacker.getLookAngle().normalize();
        var up = new Vec3(0, 1, 0);
        var right = forward.cross(up).normalize();
        var launch = forward;
        var start = attacker.getEyePosition().add(forward.scale(1.15)).add(0, -.22, 0);
        entity.setPos(start.x, start.y, start.z); entity.setDeltaMovement(launch.scale(1.25));
        entity.setYRot(attacker.getYRot()); entity.setXRot(attacker.getXRot());
        entity.setBoundingBox(entity.getBoundingBox().inflate(width * .9));
        return entity;
    }

    public void setBladeAngle(float angle) { this.getEntityData().set(BASE_ANGLE, angle); }

    public float getBladeAngle() { return this.getEntityData().get(BASE_ANGLE); }
    public void setSlashSpeed(float speed) { this.getEntityData().set(SLASH_SPEED, speed); }
    public float getSlashSpeed() { return this.getEntityData().get(SLASH_SPEED); }
    public void setWeaknessDuration(int dur) { this.getEntityData().set(WEAKNESS_DURATION, dur); }
    public int getWeaknessDuration() { return this.getEntityData().get(WEAKNESS_DURATION); }
    public void setBlindnessDuration(int dur) { this.getEntityData().set(BLINDNESS_DURATION, dur); }
    public int getBlindnessDuration() { return this.getEntityData().get(BLINDNESS_DURATION); }
    public void setWitherDuration(int dur) { this.getEntityData().set(WITHER_DURATION, dur); }
    public int getWitherDuration() { return this.getEntityData().get(WITHER_DURATION); }

    @Override


    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            // §826 用户口径：刀光改成唐横刀那种**弧面** ✓ ⇒ 不再在客户端喷横扫粒子 ✗
            //   （弧光由**服务端**生成实体 ⇒ 天然同步给所有玩家 ✓）
            return;
        }
        life++;
        if (life > maxLife || (isSwingSlash() && travelled >= SWING_MAX_RANGE)) { this.discard(); return; }

        Vec3 motion = this.getDeltaMovement();
        Vec3 currentPos = this.position();
        double step = motion.length();
        if (isSwingSlash()) step = Math.min(step, SWING_MAX_RANGE - travelled);
        Vec3 delta = motion.lengthSqr() < 1.0e-8 ? Vec3.ZERO : motion.normalize().scale(step);
        Vec3 nextPos = currentPos.add(delta);
        float width = this.getSlashWidth();

        if (isSwingSlash()) {
            hitInsideCrescent(currentPos, nextPos);
        } else {
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    this.level(), this, currentPos, nextPos,
                    this.getBoundingBox().expandTowards(delta).inflate(width * 1.5),
                    entity -> entity instanceof LivingEntity && entity != this.getOwner()
            );
            if (entityHit != null) {
                this.onHit(entityHit);
                if (hitEntities.size() > this.getPiercingLevel()) { this.discard(); return; }
            }
        }

        ClipContext clipContext = new ClipContext(
                currentPos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
        );
        BlockHitResult blockHit = this.level().clip(clipContext);
        if (blockHit.getType() != HitResult.Type.MISS) { this.onHit(blockHit); this.discard(); return; }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
        if (isSwingSlash()) {
            travelled += step;
            this.entityData.set(SLASH_SPEED, (float)travelled);
        } else {
            this.setDeltaMovement(motion.scale(0.99));
            if (motion.length() < 0.01) this.discard();
        }
    }

    /**
     * §826 <b>挥出一道悚怖钢刀光</b> ✓ —— 用户口径：「**把悚怖钢的剑气实体的横扫粒子也改成唐刀光效的样式**」✓
     *
     * <p>实现：直接复用唐横刀那套 {@link SoldierSlashEntity}（弧形面片 ＋ 弧光贴图 ＋ 加色混合 ✓
     * 见 {@code SoldierSlashRenderer}）⇒ 剑气飞过时沿轨迹留下一串**弧光** ✓，
     * 原来的 {@code SWEEP_ATTACK} / {@code DRAGON_BREATH} / {@code FLAME} 粒子已全部删除 ✗。
     *
     * <p>⚠ 只在**服务端**生成（弧光是同步实体 ⇒ 别的玩家也看得见 ✓）；客户端分支已直接 return ✓。
     */
    private void spawnTrailSeed() {
        trailSeeded = true;
        trail.clear();
    }

    private void spawnSlashArc() {
        // The blade itself is the one-shot projectile; its own entity renders the continuous tail.
    }

    public int trailSeed() { return getId() * 73471 + Float.floatToIntBits(getBladeAngle()); }
    public float trailRoll() { return trailRoll; }
    public float trailYaw(float partialTick) { return trailYaw; }
    public float trailPitch(float partialTick) { return trailPitch; }
    public float trailWidth() { return Math.max(.8f, getSlashWidth()); }
    public int trailAge() { return life; }

    /** The visible crescent and its long wake extend far beyond the projectile hitbox. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4.5); }

    @Override public boolean shouldRenderAtSqrDistance(double distanceSqr) { return distanceSqr < 128.0 * 128.0; }
    public java.util.List<Vec3> trailPoints(float partial) {
        var points = new java.util.ArrayList<Vec3>();
        points.add(getPosition(partial));
        Vec3 motion = getDeltaMovement();
        double speed = motion.length();
        if (speed < 1e-4) return points;
        Vec3 direction = motion.scale(1 / speed);
        if (isSwingSlash()) {
            for (int i = 1; i <= 16; i++) {
                double t = i / 16.0;
                Vec3 back = direction.scale(-t * 1.25);
                Vec3 width = new Vec3(-direction.z, 0, direction.x).normalize().scale(Math.sin(Math.PI*t)*.20);
                points.add(getPosition(partial).add(back).add(width));
            }
            return points;
        }
        var right = direction.cross(new Vec3(0,1,0));
        if (right.lengthSqr() < 1e-4) right = direction.cross(new Vec3(1,0,0));
        right = right.normalize();
        var normal = direction.cross(right).normalize();
        for (int i=1; i<=10; i++) {
            double t=i/10.0;
            double envelope=Math.sin(Math.PI*t);
            double wave=Math.sin((life*.55)+t*7)*.14*envelope;
            points.add(getPosition(partial).subtract(direction.scale(t*(.65+Math.min(3.4,speed)*1.05)))
                    .add(right.scale(wave)).add(normal.scale(Math.cos(life*.32+t*5)*.09*envelope)));
        }
        return points;
    }
    private void hitInsideCrescent(Vec3 start, Vec3 end) {
        Vec3 direction = getDeltaMovement().normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 perpendicular = up.subtract(direction.scale(up.dot(direction)));
        if (perpendicular.lengthSqr() < 1.0e-6) perpendicular = new Vec3(1, 0, 0).subtract(direction.scale(direction.x));
        perpendicular = perpendicular.normalize();
        double roll = Math.toRadians(bladeAngle());
        Vec3 rolled = perpendicular.scale(Math.cos(roll)).add(direction.cross(perpendicular).scale(Math.sin(roll))).normalize();
        double tilt = Math.toRadians(55);
        Vec3 axisU = direction.scale(Math.cos(tilt)).add(rolled.scale(Math.sin(tilt))).normalize();
        Vec3 axisV = direction.cross(axisU).normalize();
        double radius = 1.5 * Math.max(.8, getSlashWidth());
        double halfSpan = Math.toRadians(76);
        double bladeHalfThickness = radius * .40;
        var broad = getBoundingBox().inflate(radius + getSlashWidth()).expandTowards(end.subtract(start));
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, broad,
                e -> e != getOwner() && e.isAlive() && !e.isSpectator() && !hitEntities.contains(e.getUUID()))) {
            AABB box = target.getBoundingBox().inflate(.08);
            Vec3 center = box.getCenter();
            double tolerance = Math.sqrt(target.getBbWidth() * target.getBbWidth() * .5
                    + target.getBbHeight() * target.getBbHeight() * .25) + bladeHalfThickness;
            boolean struck = false;
            // Sweep samples along the actual 152-degree blade surface from its inner edge to the tip.
            for (int i = 0; i <= 32 && !struck; i++) {
                double theta = -halfSpan + 2 * halfSpan * i / 32.0;
                Vec3 radial = axisU.scale(Math.cos(theta)).add(axisV.scale(Math.sin(theta)));
                Vec3 bladeAtStart = start.add(radial.scale(radius));
                Vec3 bladeAtEnd = end.add(radial.scale(radius));
                Vec3 closest = closestOnSegment(center, bladeAtStart, bladeAtEnd);
                struck = box.distanceToSqr(closest) <= tolerance * tolerance;
                // Include the full radial thickness, not merely the centerline of the crescent.
                if (!struck) {
                    Vec3 outerStart = bladeAtStart.add(radial.scale(bladeHalfThickness));
                    Vec3 outerEnd = bladeAtEnd.add(radial.scale(bladeHalfThickness));
                    struck = box.distanceToSqr(closestOnSegment(center, outerStart, outerEnd)) <= tolerance * tolerance;
                }
            }
            if (struck) {
                this.onHit(new EntityHitResult(target));
                if (hitEntities.size() > getPiercingLevel()) return;
            }
        }
    }

    private static Vec3 closestOnSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double denom = ab.lengthSqr();
        if (denom < 1.0e-10) return a;
        double t = Math.max(0, Math.min(1, point.subtract(a).dot(ab) / denom));
        return a.add(ab.scale(t));
    }

    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        if (target == null) return;
        Entity owner = this.getOwner();
        if (owner != null && target == owner) return;
        UUID targetUUID = target.getUUID();
        if (hitEntities.contains(targetUUID)) return;
        if (target instanceof LivingEntity living) {
            float damage = this.getDamage();
            // §806 ★先试「都瓦克因 × 龙类」的真伤 ✓；不适用则★照旧 magic ✓（★不可被龙钢盖甲免疫 ✓）
            boolean hurt = com.mofengbaizhi.tinkersnewlife.content.handler.DragonsteelHandler
                    .dovahkiinTrueStrike(this.level(),
                            owner instanceof net.minecraft.world.entity.LivingEntity le ? le : null, living, damage);
            if (!hurt) {
                hurt = living.hurt(this.damageSources().magic(), damage);
            }
            if (hurt) {
                living.invulnerableTime = 0;
                hitEntities.add(targetUUID);
                int weaknessDur = this.getWeaknessDuration();
                int blindnessDur = this.getBlindnessDuration();
                int witherDur = this.getWitherDuration();
                if (weaknessDur > 0) living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weaknessDur, 1));
                if (blindnessDur > 0) living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindnessDur, 0));
                if (witherDur > 0) living.addEffect(new MobEffectInstance(MobEffects.WITHER, witherDur, 1));
                float width = this.getSlashWidth();
                for (int i = 0; i < 25; i++) {
                    double dx = (this.random.nextDouble() - 0.5) * width * 2.0;
                    double dy = (this.random.nextDouble() - 0.5) * width * 1.5;
                    double dz = (this.random.nextDouble() - 0.5) * width * 2.0;
                    this.level().addParticle(ParticleTypes.EXPLOSION,
                            target.getX() + dx, target.getY() + dy, target.getZ() + dz, 0, 0, 0);
                }
                this.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.8f);
                if (hitEntities.size() > this.getPiercingLevel()) this.discard();
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        float width = this.getSlashWidth();
        for (int i = 0; i < 15; i++) {
            double dx = (this.random.nextDouble() - 0.5) * width;
            double dy = (this.random.nextDouble() - 0.5) * width * 0.6;
            double dz = (this.random.nextDouble() - 0.5) * width;
            this.level().addParticle(ParticleTypes.EXPLOSION,
                    this.getX() + dx, this.getY() + dy, this.getZ() + dz, 0, 0, 0);
        }
        this.discard();
    }

    // ⭐ 不再重写 getOwner()：基类 Projectile.getOwner() 通过 ownerUUID 直接 level.getEntity()（O(1)）。
    // 原重写每 tick 做 64 格全实体扫描，且主人离远后斩击可误伤自己。
    @Override
    public void setOwner(@Nullable Entity entity) {
        super.setOwner(entity);
        if (entity != null) this.setOwnerUUID(entity.getUUID());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.setDamage(compound.getFloat("damage"));
        this.setBladeAngle(compound.getFloat("bladeAngle"));
        if (compound.hasUUID("owner")) this.setOwnerUUID(compound.getUUID("owner"));
        this.setPiercingLevel(compound.getInt("piercing"));
        this.setSlashWidth(compound.getFloat("width"));
        this.setSlashSpeed(compound.getFloat("speed"));
        this.setWeaknessDuration(compound.getInt("weaknessDur"));
        this.setBlindnessDuration(compound.getInt("blindnessDur"));
        this.setWitherDuration(compound.getInt("witherDur"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putFloat("damage", this.getDamage());
        compound.putFloat("bladeAngle", this.getBladeAngle());
        UUID uuid = this.getOwnerUUID();
        if (uuid != null) compound.putUUID("owner", uuid);
        compound.putInt("piercing", this.getPiercingLevel());
        compound.putFloat("width", this.getSlashWidth());
        compound.putFloat("speed", this.getSlashSpeed());
        compound.putInt("weaknessDur", this.getWeaknessDuration());
        compound.putInt("blindnessDur", this.getBlindnessDuration());
        compound.putInt("witherDur", this.getWitherDuration());
    }

    @Override
    public boolean isPickable() { return false; }
}