package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordTargets;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public class YoYoEntity extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = key(EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<ItemStack> APPEARANCE = key(EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<String> BOWSTRING = key(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> FLAGS = key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POSE = key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YAW = key(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH = key(EntityDataSerializers.FLOAT);

    public static final int PHASE_FLYING = 0;
    public static final int PHASE_RETURNING = 1;
    private static final int BASE_SWEEP_TICKS = 16;
    private static final float BASE_ATTACK_SPEED = 1.5F;
    private static final EntityDataAccessor<Integer> SWEEP_DURATION = key(EntityDataSerializers.INT);
    private static final int THRUST = 1, REVERSE = 2, OFFHAND = 4;
    private static final double BASE_SPEED = 5, HIT_RADIUS = .45;
    private static final ThreadLocal<LivingEntity> SUPPRESS_KNOCKBACK = new ThreadLocal<>();
    private ItemStack held = ItemStack.EMPTY;
    private ItemStack legacyReturn = ItemStack.EMPTY;
    private static final int REEL_COOLDOWN_TICKS = 10;
    private double flightSpeed;
    private double range;
    private float frameDamage;
    private double sweepLength;
    private double ropeLength;
    private boolean awaitingFirstRelease = true;
    private Vec3 sweepOrigin;
    private int age;

    private static <T> EntityDataAccessor<T> key(EntityDataSerializer<T> serializer) {
        return SynchedEntityData.defineId(YoYoEntity.class, serializer);
    }

    public YoYoEntity(EntityType<? extends Entity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public YoYoEntity(Player owner, InteractionHand hand, ItemStack stack, float attackDamage, float attackSpeed,
                      String bowstring, boolean thrust, boolean reverse) {
        this(ModEntities.YO_YO.get(), owner.level());
        held = stack;
        float speedFactor = Float.isFinite(attackSpeed) ? Math.max(.1F, attackSpeed / BASE_ATTACK_SPEED) : 1F;
        flightSpeed = BASE_SPEED * speedFactor * (2.0 / 3.0);
        entityData.set(SWEEP_DURATION, Math.max(4, Math.round(BASE_SWEEP_TICKS / speedFactor)));
        this.range = Math.min(30F, attackDamage);
        this.frameDamage = attackDamage * .1F;
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        entityData.set(APPEARANCE, stack.copy());
        entityData.set(BOWSTRING, bowstring);
        entityData.set(FLAGS, (thrust ? THRUST : 0) | (reverse ? REVERSE : 0)
                | (hand == InteractionHand.OFF_HAND ? OFFHAND : 0));
        entityData.set(YAW, owner.getYRot());
        entityData.set(PITCH, owner.getXRot());
        sweepOrigin = handPosition(owner, 1);
        if (!thrust) {
            Vec3 eyes = owner.getEyePosition();
            Vec3 end = clip(eyes, eyes.add(getLaunchDir().scale(range * .5)));
            var hit = ProjectileUtil.getEntityHitResult(owner, eyes, end, new AABB(eyes, end).inflate(1),
                    target -> target instanceof LivingEntity living && FlyingSwordTargets.canAttack(owner, living),
                    eyes.distanceToSqr(end));
            sweepLength = eyes.distanceTo(hit == null ? end : hit.getLocation());
        }
        setPos(sweepOrigin);
    }

    @Override protected void defineSynchedData() {
        entityData.define(OWNER, Optional.empty());
        entityData.define(APPEARANCE, ItemStack.EMPTY);
        entityData.define(BOWSTRING, "");
        entityData.define(FLAGS, 0);
        entityData.define(POSE, 0);
        entityData.define(SWEEP_DURATION, BASE_SWEEP_TICKS);
        entityData.define(YAW, 0F);
        entityData.define(PITCH, 0F);
    }

    public UUID getOwnerUUID() { return entityData.get(OWNER).orElse(null); }
    public ItemStack getAppearance() { return entityData.get(APPEARANCE); }
    public ItemStack getAttackStack() { return held; }
    public int getPhase() { return entityData.get(POSE) >> 8; }
    private boolean flag(int bit) { return (entityData.get(FLAGS) & bit) != 0; }
    public boolean isThrust() { return flag(THRUST); }
    public InteractionHand hand() { return flag(OFFHAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND; }
    public HumanoidArm arm(Player player) {
        return flag(OFFHAND) ? player.getMainArm().getOpposite() : player.getMainArm();
    }
    public float aimYaw() { return entityData.get(YAW); }
    public float aimPitch() { return entityData.get(PITCH); }
    public Vec3 getLaunchDir() { return Vec3.directionFromRotation(aimPitch(), aimYaw()); }
    private Vec3 side() { return Vec3.directionFromRotation(0, aimYaw() + 90); }

    private float phaseAge(float partial) { return (entityData.get(POSE) & 255) + partial; }
    public float armPitch(float partial) {
        if (!flag(THRUST)) return -1.1F;
        if (getPhase() == PHASE_RETURNING) return -1.57F - .95F * Math.min(1F, phaseAge(partial) / 3F);
        return -1.57F + .6F * (1F - Math.min(1F, phaseAge(partial) / 2F));
    }
    public float armYaw(float partial) {
        if (flag(THRUST)) return 0;
        return (flag(REVERSE) ? -1 : 1) * (.75F - 1.5F * Math.min(1F, phaseAge(partial) / entityData.get(SWEEP_DURATION)));
    }
    public Vec3 handPosition(Player owner, float partial) {
        int sign = arm(owner) == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 direction = Vec3.directionFromRotation(aimPitch() + 90 + (float) Math.toDegrees(armPitch(partial)),
                aimYaw() - (float) Math.toDegrees(armYaw(partial)));
        return owner.getPosition(partial).add(0, owner.getEyeHeight() - .22, 0)
                .add(side().scale(sign * .31)).add(direction.scale(.59));
    }

    public static YoYoEntity findAttack(Player player) {
        var attacks = player.level().getEntitiesOfClass(YoYoEntity.class, player.getBoundingBox().inflate(34),
                attack -> !attack.isRemoved() && !attack.getAppearance().isEmpty()
                        && player.getUUID().equals(attack.getOwnerUUID()));
        return attacks.isEmpty() ? null : attacks.get(0);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        Player owner = getOwnerUUID() == null ? null : level().getPlayerByUUID(getOwnerUUID());
        if (sweepOrigin == null) {
            if (!legacyReturn.isEmpty() && owner != null && owner.isAlive()) owner.getInventory().add(legacyReturn);
            if (!legacyReturn.isEmpty()) spawnAtLocation(legacyReturn);
            legacyReturn = ItemStack.EMPTY;
            discard();
            return;
        }
        var tool = ToolHelper.getToolStack(held);
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.getItemInHand(hand()) != held
                || tool == null || tool.isBroken() || distanceTo(owner) > range + 3) {
            discard();
            return;
        }

        if (isThrust()) {
            tickThrust(owner);
        } else {
            tickSweep(owner);
        }
    }

    private void tickSweep(Player owner) {
        entityData.set(POSE, ++age);
        int duration = entityData.get(SWEEP_DURATION);
        double progress = (double) age / duration;
        double angle = 2 * Math.PI * progress;
        double forward = sweepLength * .5 * (1 - Math.cos(angle));
        double lateral = sweepLength * .22 * Math.sin(angle) * (flag(REVERSE) ? -1 : 1);
        Vec3 hand = handPosition(owner, 1);
        Vec3 anchor = sweepOrigin.lerp(hand, progress * progress);
        Vec3 destination = anchor.add(getLaunchDir().scale(forward)).add(side().scale(lateral));
        moveAndHit(owner, clip(hand, destination));
        if (age >= duration) discard();
    }

    private void tickThrust(Player owner) {
        boolean pressing = owner.isUsingItem() && owner.getUsedItemHand() == hand()
                && owner.getUseItem().getItem() == held.getItem();
        if (!pressing) awaitingFirstRelease = false;
        boolean reeling = pressing && !awaitingFirstRelease;
        int phase = reeling ? PHASE_RETURNING : PHASE_FLYING;
        if (phase != getPhase()) age = 0;
        age = Math.min(255, age + 1);
        entityData.set(POSE, phase << 8 | age);
        entityData.set(YAW, owner.getYRot());
        entityData.set(PITCH, owner.getXRot());

        ropeLength = reeling ? Math.max(0, ropeLength - flightSpeed * .75) : Math.min(range, ropeLength + flightSpeed);
        Vec3 hand = handPosition(owner, 1);
        Vec3 destination = clip(hand, hand.add(getLaunchDir().scale(ropeLength)));
        moveAndHit(owner, destination);
        if (ropeLength == 0) {
            owner.getCooldowns().addCooldown(held.getItem(), REEL_COOLDOWN_TICKS);
            owner.stopUsingItem();
            discard();
        }
    }

    private Vec3 clip(Vec3 from, Vec3 to) {
        var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.MISS) return to;
        double reach = Math.max(0, from.distanceTo(hit.getLocation()) - .03);
        return from.add(to.subtract(from).normalize().scale(reach));
    }

    private void moveAndHit(Player owner, Vec3 destination) {
        Vec3 from = position();
        Vec3 to = clip(from, destination);
        setPos(to);
        var type = level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.PLAYER_ATTACK);
        var source = new DamageSource(type, this, owner);
        var area = new AABB(from, to).inflate(HIT_RADIUS);
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
                candidate -> FlyingSwordTargets.canAttack(owner, candidate))) {
            var hitbox = target.getBoundingBox().inflate(HIT_RADIUS);
            if (!hitbox.contains(from) && !hitbox.contains(to) && hitbox.clip(from, to).isEmpty()) continue;
            Vec3 center = target.getBoundingBox().getCenter();
            if (clip(hitbox.clip(from, to).orElse(to), center).distanceToSqr(center) > .01) continue;
            hit(owner, target, source);
            var tool = ToolHelper.getToolStack(held);
            if (isRemoved() || owner.getItemInHand(hand()) != held || tool == null || tool.isBroken()) {
                discard();
                return;
            }
        }
    }

    private void hit(Player owner, LivingEntity target, DamageSource source) {
        int immunity = target.invulnerableTime;
        LivingEntity suppressed = SUPPRESS_KNOCKBACK.get();
        target.invulnerableTime = 0;
        SUPPRESS_KNOCKBACK.set(target);
        boolean landed;
        try {
            landed = target.hurt(source, frameDamage);
        } finally {
            target.invulnerableTime = immunity;
            if (suppressed == null) SUPPRESS_KNOCKBACK.remove();
            else SUPPRESS_KNOCKBACK.set(suppressed);
        }
        if (!landed) return;
        if (flag(THRUST)) {
            Vec3 direction = getLaunchDir();
            target.knockback(.4, -direction.x, -direction.z);
        }
        if (!owner.getAbilities().instabuild) {
            int unbreaking = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, held);
            if (owner.getRandom().nextInt(unbreaking + 1) == 0) {
                var tool = ToolHelper.getToolStack(held);
                if (tool != null) ToolDamageUtil.damage(tool, 1, owner, held);
            }
        }
    }

    @SubscribeEvent
    public static void suppressContactKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() == SUPPRESS_KNOCKBACK.get()) event.setCanceled(true);
    }

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("YoYoOwner")) entityData.set(OWNER, Optional.of(tag.getUUID("YoYoOwner")));
        if (tag.contains("YoYoReturnStack")) legacyReturn = ItemStack.of(tag.getCompound("YoYoReturnStack"));
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (!legacyReturn.isEmpty()) {
            tag.put("YoYoReturnStack", legacyReturn.save(new CompoundTag()));
            if (getOwnerUUID() != null) tag.putUUID("YoYoOwner", getOwnerUUID());
        }
    }
}
