package com.mofengbaizhi.tinkersnewlife.content.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

public final class ClayDouble extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(ClayDouble.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> GESTURE =
            SynchedEntityData.defineId(ClayDouble.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DEPARTURE =
            SynchedEntityData.defineId(ClayDouble.class, EntityDataSerializers.INT);
    public static final int SHAPE_TICKS = 20;
    public static final int MORPH_TICKS = 32;
    public static final int DEPARTURE_TICKS = 32;
    private int lifetime, interval, count, remainingGesture;

    public ClayDouble(EntityType<? extends ClayDouble> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
        entityData.define(GESTURE, 0);
        entityData.define(DEPARTURE, 0);
    }

    public void initialize(Player owner, double health, int duration, int interval, int count) {
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        this.lifetime = duration;
        this.interval = interval;
        this.count = count;
        getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(health);
        setHealth((float) health);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setItemSlot(slot, owner.getItemBySlot(slot).copy());
        }
        setPersistenceRequired();
    }

    public Player owner() { return entityData.get(OWNER).map(level()::getPlayerByUUID).orElse(null); }
    public int gesture() { return entityData.get(GESTURE); }
    public int departureTicks() { return entityData.get(DEPARTURE); }

    public void beginDeparture() {
        if (level().isClientSide || departureTicks() > 0) return;
        entityData.set(DEPARTURE, 1);
        entityData.set(GESTURE, 0);
        setNoAi(true);
        setInvulnerable(true);
        getNavigation().stop();
        setDeltaMovement(0, 0, 0);
        for (EquipmentSlot slot : EquipmentSlot.values()) setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        if (level() instanceof ServerLevel world) world.sendParticles(ParticleTypes.POOF,
                getX(), getY() + .8, getZ(), 28, .45, .6, .45, .04);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new PanicGoal(this, 1.35) {
            @Override public boolean canUse() {
                Player owner = owner();
                return owner != null && departureTicks() == 0 && super.canUse()
                        && owner.distanceToSqr(posX, posY, posZ) <= 144;
            }
            @Override public boolean canContinueToUse() {
                Player owner = owner();
                return owner != null && departureTicks() == 0 && distanceToSqr(owner) < 144
                        && super.canContinueToUse();
            }
        });
    }
    @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (!level().isClientSide) {
            setHealth(1);
            beginDeparture();
        }
    }

    @Override public net.minecraft.world.item.ItemStack getItemBySlot(EquipmentSlot slot) {
        if (level().isClientSide && tickCount < MORPH_TICKS) return net.minecraft.world.item.ItemStack.EMPTY;
        return super.getItemBySlot(slot);
    }

    @Override protected void dropEquipment() {}
    @Override public boolean canPickUpLoot() { return false; }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        Player owner = owner();
        if (departureTicks() > 0) {
            int age = departureTicks();
            if (age >= DEPARTURE_TICKS) discard();
            else entityData.set(DEPARTURE, age + 1);
            return;
        }
        if (owner == null || !owner.isAlive() || tickCount >= lifetime) { beginDeparture(); return; }
        restrictTo(owner.blockPosition(), 12);
        if (distanceToSqr(owner) >= 144) {
            getNavigation().moveTo(owner, 1.35);
        }
        if (tickCount < MORPH_TICKS) {
            getNavigation().stop();
            return;
        }
        if (remainingGesture > 0 && --remainingGesture == 0) entityData.set(GESTURE, 0);
        if ((tickCount - MORPH_TICKS) % Math.max(1, interval) != 0) return;
        remainingGesture = 12;
        entityData.set(GESTURE, remainingGesture);
        var mobs = world.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(16),
                mob -> mob.isAlive() && mob.getTarget() == owner);
        mobs.sort(Comparator.comparingDouble(this::distanceToSqr));
        for (int i = 0; i < Math.min(count, mobs.size()); i++) {
            Mob mob = mobs.get(i);
            mob.setTarget(this);
            if (mob.getTarget() == this) world.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    mob.getX(), mob.getBbHeight() + mob.getY() + .25, mob.getZ(), 1, 0, 0, 0, 0);
        }
    }
}
