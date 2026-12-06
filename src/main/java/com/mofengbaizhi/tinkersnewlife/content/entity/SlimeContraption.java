package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.UUID;

public final class SlimeContraption extends PathfinderMob implements GeoEntity {
    public static final double RANGE = 16;
    private static final EntityDataAccessor<ItemStack> TOOL =
            SynchedEntityData.defineId(SlimeContraption.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> AWAY =
            SynchedEntityData.defineId(SlimeContraption.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> AIM_YAW =
            SynchedEntityData.defineId(SlimeContraption.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AIM_PITCH =
            SynchedEntityData.defineId(SlimeContraption.class, EntityDataSerializers.FLOAT);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private UUID ownerId;
    private long expires;
    private double damageMultiplier, speedMultiplier;
    private long nextAttack;
    private float previousVisualYaw, visualYaw, previousVisualPitch, visualPitch;
    private long releaseSlimeAt;
    private LivingEntity slimeTarget;
    private long nextIdle;
    private int summonRevealTicks;
    private int vanishTicks;

    public SlimeContraption(EntityType<? extends SlimeContraption> type, Level level) { super(type, level); }

    public void initialize(Player owner, int health, double damage, double speed, int seconds) {
        ownerId = owner.getUUID();
        expires = level().getGameTime() + 20L * seconds;
        damageMultiplier = damage;
        speedMultiplier = speed;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        setHealth(health);
        ItemStack offhand = owner.getOffhandItem();
        if (offhand.getItem() instanceof IModifiable && !ToolStack.from(offhand).isBroken()
                && (ranged(offhand) || ToolStack.from(offhand).getStats().getContainedStats().contains(ToolStats.ATTACK_DAMAGE))) {
            entityData.set(TOOL, offhand.copyWithCount(1));
        }
        setPersistenceRequired();
        summonRevealTicks = 4;
        setInvisible(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TOOL, ItemStack.EMPTY);
        entityData.define(AWAY, false);
        entityData.define(AIM_YAW, 0F);
        entityData.define(AIM_PITCH, 0F);
    }

    public ItemStack displayTool() { return entityData.get(AWAY) ? ItemStack.EMPTY : entityData.get(TOOL); }
    public void setToolAway(boolean away) { entityData.set(AWAY, away); }
    public float aimYaw(float partialTick) { return Mth.rotLerp(partialTick, previousVisualYaw, visualYaw); }
    public float aimPitch(float partialTick) { return Mth.lerp(partialTick, previousVisualPitch, visualPitch); }
    public Vec3 mountPosition() { return position().add(0, .96, 0); }
    public static boolean ranged(ItemStack tool) {
        return !tool.isEmpty() && ToolStack.from(tool).getStats().getContainedStats().contains(ToolStats.DRAW_SPEED);
    }

    @Override public boolean isPushable() { return false; }
    @Override public void knockback(double strength, double x, double z) {}

    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            previousVisualYaw = visualYaw;
            previousVisualPitch = visualPitch;
            visualYaw = Mth.approachDegrees(visualYaw, entityData.get(AIM_YAW), 12F);
            visualPitch = Mth.approach(visualPitch, entityData.get(AIM_PITCH), 8F);
            return;
        }
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        long now = world.getGameTime();
        Player owner = ownerId == null ? null : world.getPlayerByUUID(ownerId);
        if (vanishTicks > 0 || now >= expires || owner == null || !owner.isAlive()) {
            if (vanishTicks == 0) {
                poof(world);
                vanishTicks = 4;
            } else if (--vanishTicks == 0) {
                discard();
            }
            return;
        }
        if (summonRevealTicks > 0) {
            if (summonRevealTicks == 4) poof(world);
            if (--summonRevealTicks == 0) setInvisible(false);
            return;
        }
        if (releaseSlimeAt != 0 && now >= releaseSlimeAt) {
            if (valid(slimeTarget, owner) && hasLineOfSight(slimeTarget)) {
                aimAtEyes(slimeTarget);
                shoot(owner, slimeTarget, ItemStack.EMPTY);
                slimeTarget = null;
                releaseSlimeAt = 0;
                return;
            }
            releaseSlimeAt = 0;
            slimeTarget = null;
        }
        if (tickCount % 5 == 1 || getTarget() != null && !valid(getTarget(), owner)) {
            LivingEntity recent = owner.getLastHurtMob();
            if (owner.tickCount - owner.getLastHurtMobTimestamp() > 200) recent = null;
            LivingEntity assisted = recent;
            setTarget(world.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(RANGE),
                            mob -> (mob.getTarget() == owner || mob instanceof NeutralMob neutral && neutral.isAngryAt(owner))
                                    && valid(mob, owner) && hasLineOfSight(mob)).stream()
                    .min(Comparator.comparingDouble(this::distanceToSqr))
                    .map(LivingEntity.class::cast)
                    .orElse(valid(assisted, owner) && hasLineOfSight(assisted) ? assisted : null));
        }
        LivingEntity target = releaseSlimeAt != 0 ? slimeTarget : getTarget();
        if (!valid(target, owner) || !hasLineOfSight(target)) {
            entityData.set(AIM_PITCH, 0F);
            if (now >= nextIdle && releaseSlimeAt == 0) {
                nextIdle = now + 80 + random.nextInt(81);
                triggerAnim("motion", "idle_double_bounce");
                playSound(SoundEvents.SLIME_JUMP, .65F, 1.1F);
            }
            return;
        }
        nextIdle = now + 60;
        aimAtEyes(target);
        if (now < nextAttack || entityData.get(AWAY) || releaseSlimeAt != 0 || speedMultiplier <= 0) return;
        ItemStack tool = entityData.get(TOOL);
        double rate = tool.isEmpty() ? 1 : ToolStack.from(tool).getStats().get(ranged(tool) ? ToolStats.DRAW_SPEED : ToolStats.ATTACK_SPEED);
        nextAttack = now + Math.max(1, (long) Math.ceil(20 / (Math.max(.01, rate) * speedMultiplier)));
        if (tool.isEmpty()) {
            slimeTarget = target;
            releaseSlimeAt = now + 9;
            nextAttack = Math.max(nextAttack, now + 17);
            triggerAnim("motion", "slimeball_throw");
        } else if (shoot(owner, target, tool)) {
            triggerAnim("motion", "armed_recoil");
        }
    }

    private void poof(ServerLevel world) {
        world.sendParticles(ParticleTypes.POOF, getX(), getY(.48), getZ(), 32, .28, .29, .28, .035);
    }

    private void aimAtEyes(LivingEntity target) {
        // The slime_pitch bone pivots at model height 9.1 pixels, below the equipment mount.
        Vec3 aim = target.getEyePosition().subtract(position().add(0, 9.1 / 16, 0));
        if (aim.horizontalDistanceSqr() > 1.0E-8) {
            entityData.set(AIM_YAW, (float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
        }
        entityData.set(AIM_PITCH, (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
    }

    private boolean valid(LivingEntity target, Player owner) {
        return target != null && target != this && target != owner && target.isAlive() && !target.isSpectator()
                && !(target instanceof Player player && !owner.canHarmPlayer(player))
                && !owner.isAlliedTo(target) && distanceToSqr(target) <= RANGE * RANGE;
    }

    private boolean shoot(Player owner, LivingEntity target, ItemStack tool) {
        boolean ranged = ranged(tool);
        float velocity = ranged ? Math.max(.2F, 3F * ToolStack.from(tool).getStats().get(ToolStats.VELOCITY)) : 1.1F;
        double base = 2;
        if (!tool.isEmpty()) {
            var stats = ToolStack.from(tool);
            var damageStat = ranged ? ToolStats.PROJECTILE_DAMAGE : ToolStats.ATTACK_DAMAGE;
            base = ConditionalStatModifierHook.getModifiedStat(stats, this, damageStat, stats.getStats().get(damageStat));
        }
        ContraptionShot shot = ModEntities.CONTRAPTION_SHOT.get().create(level());
        if (shot == null) return false;
        shot.launch(this, owner, target, tool, ranged, (float) Mth.clamp(base * damageMultiplier, 0, Float.MAX_VALUE), velocity);
        if (!level().addFreshEntity(shot)) return false;
        if (!tool.isEmpty() && !ranged) setToolAway(true);
        playSound(SoundEvents.SLIME_JUMP, .75F, 1.2F);
        return true;
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animationCache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var controller = new AnimationController<>(this, "motion", 0, state -> PlayState.STOP);
        for (String clip : new String[]{"armed_recoil", "slimeball_throw", "idle_double_bounce"}) {
            controller.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.slime_contraption." + clip));
        }
        controllers.add(controller);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerId != null) tag.putUUID("Owner", ownerId);
        tag.putLong("Expires", expires);
        tag.putDouble("Damage", damageMultiplier);
        tag.putDouble("Speed", speedMultiplier);
        tag.put("Tool", entityData.get(TOOL).save(new CompoundTag()));
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setInvisible(false);
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        expires = tag.getLong("Expires");
        damageMultiplier = tag.getDouble("Damage");
        speedMultiplier = tag.getDouble("Speed");
        entityData.set(TOOL, ItemStack.of(tag.getCompound("Tool")));
    }
}
