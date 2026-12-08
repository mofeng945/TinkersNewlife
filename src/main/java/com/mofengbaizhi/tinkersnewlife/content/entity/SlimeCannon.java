package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import java.util.List;

public final class SlimeCannon extends Entity {
    private static final EntityDataAccessor<Boolean> FLIGHT = SynchedEntityData.defineId(SlimeCannon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GLIDING = SynchedEntityData.defineId(SlimeCannon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(SlimeCannon.class, EntityDataSerializers.FLOAT);
    private static final DustParticleOptions TRAIL = new DustParticleOptions(new Vector3f(.53F, .22F, .71F), 1.25F);
    private static final byte FIRE_EVENT = 61;
    private int lifetime;
    private int clientFireTick = -100;

    public float recoilAge(float partialTick) { return tickCount - clientFireTick + partialTick; }

    @Override public void handleEntityEvent(byte event) {
        if (event == FIRE_EVENT) clientFireTick = tickCount;
        else super.handleEntityEvent(event);
    }

    public SlimeCannon(EntityType<? extends SlimeCannon> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData() {
        entityData.define(FLIGHT, false);
        entityData.define(GLIDING, false);
        entityData.define(SPEED, 1F);
    }

    public void initialize(int duration, float speed) {
        lifetime = duration;
        entityData.set(SPEED, speed);
    }

    public boolean inFlight() { return entityData.get(FLIGHT); }
    public boolean gliding() { return entityData.get(GLIDING); }
    @Override public boolean isPickable() { return !inFlight(); }
    @Override public double getPassengersRidingOffset() { return inFlight() ? 0 : .32; }
    @Override protected boolean canAddPassenger(Entity entity) { return getPassengers().isEmpty() && entity instanceof Player; }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (inFlight() || isVehicle() || player.isPassenger() || player.isSpectator()) return InteractionResult.PASS;
        if (!level().isClientSide && !player.startRiding(this)) return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public Vec3 launchVelocity(Player player) { return player.getLookAngle().scale(entityData.get(SPEED)); }

    public void launch(ServerPlayer player) {
        if (inFlight() || player.getVehicle() != this) return;
        var seat = ModEntities.SLIME_CANNON.get().create(level());
        if (seat == null) return;
        seat.entityData.set(FLIGHT, true);
        seat.entityData.set(GLIDING, player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player));
        seat.setPos(player.position());
        seat.setDeltaMovement(launchVelocity(player));
        if (!level().addFreshEntity(seat)) return;
        Vec3 launchPosition = player.position();
        player.stopRiding();
        if (!player.startRiding(seat, true)) {
            seat.discard();
            return;
        }
        seat.setPos(launchPosition);
        seat.positionRider(player);
        setRot(player.getYRot(), player.getXRot());
        level().broadcastEntityEvent(this, FIRE_EVENT);
        playSound(SoundEvents.GENERIC_EXPLODE, 1.5F, .9F);
    }

    public static Vec3 nextVelocity(Vec3 velocity) { return velocity.scale(.95).add(0, -.04, 0); }

    public static void preventFlightDismount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof SlimeCannon cannon
                && cannon.inFlight() && !cannon.isRemoved() && event.getEntityMounting().isAlive()) event.setCanceled(true);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (!inFlight()) {
            if (--lifetime <= 0) discard();
            else if (getFirstPassenger() instanceof Player player) setRot(player.getYRot(), player.getXRot());
            return;
        }
        if (!(getFirstPassenger() instanceof ServerPlayer player) || !player.isAlive()) {
            discard();
            return;
        }

        Vec3 velocity = getDeltaMovement();
        if (gliding()) velocity = velocity.lerp(player.getLookAngle().scale(velocity.length()), .08);
        Vec3 allowed = Entity.collideBoundingBox(player, velocity, player.getBoundingBox(), level(), List.of());
        boolean blockHit = allowed.distanceToSqr(velocity) > 1E-8;
        Vec3 start = player.getBoundingBox().getCenter();
        Vec3 end = start.add(allowed);
        var target = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                level(), player, start, end, player.getBoundingBox().expandTowards(allowed).inflate(.4),
                e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator()
                        && (!(living instanceof Player other) || player.canHarmPlayer(other)), .25F);
        if (target != null) allowed = target.getLocation().subtract(start);
        setPos(position().add(allowed));
        positionRider(player);
        player.fallDistance = 0;
        ((ServerLevel) level()).sendParticles(TRAIL, getX(), getY() + .65, getZ(), 3, .15, .12, .15, .015);
        if (target != null || blockHit || tickCount >= 240 || getY() < level().getMinBuildHeight() - 8) {
            discard();
            if (target != null || blockHit) {
                var registry = level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
                var type = registry.getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, TinkersNewlife.prefix("slime_cannon_impact")));
                Entity victim = target != null ? target.getEntity() : player;
                DamageSource source = target != null ? new DamageSource(type, player) : new DamageSource(type);
                if (!(victim instanceof Player protectedPlayer) || !protectedPlayer.getAbilities().invulnerable) {
                    victim.hurt(source, (float) (4 * velocity.lengthSqr()));
                }
            }
            return;
        }
        setDeltaMovement(nextVelocity(velocity));
        hasImpulse = true;
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return inFlight() ? position() : super.getDismountLocationForPassenger(passenger);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
