package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.IronSpellsEntities;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MagmaClusterSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.magma_ball.FireBomb;
import io.redspace.ironsspellbooks.network.particles.FieryExplosionParticlesPacket;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class MagmaClusterBomb extends ThrowableProjectile {
    public static final int FUSE = 30;
    private static final EntityDataAccessor<Boolean> CHILD =
            SynchedEntityData.defineId(MagmaClusterBomb.class, EntityDataSerializers.BOOLEAN);
    private float damage;
    private float radius;
    private int count;

    public MagmaClusterBomb(EntityType<? extends MagmaClusterBomb> type, Level level) {
        super(type, level);
    }

    @Override protected void defineSynchedData() { entityData.define(CHILD, false); }

    public boolean isChild() { return entityData.get(CHILD); }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    public void launch(ServerPlayer owner, Vec3 origin, Vec3 velocity, float damage, float radius, int count, boolean child) {
        setOwner(owner);
        setPos(origin);
        setDeltaMovement(velocity);
        entityData.set(CHILD, child);
        this.damage = damage;
        this.radius = radius;
        this.count = count;
    }

    @Override protected boolean canHitEntity(Entity entity) { return false; }

    @Override protected void onHitBlock(BlockHitResult hit) {
        if (level().isClientSide) return;
        setNoGravity(true);
        // ThrowableProjectile still applies its final movement after onHitBlock returns.
        setDeltaMovement(hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.04))
                .subtract(position()));
    }

    @Override public void tick() {
        if (isNoGravity()) setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (!level().isClientSide && isChild() && tickCount >= FUSE) {
            if (getOwner() instanceof ServerPlayer player && SpellRegistry.getSpell(MagmaClusterSpell.ID) instanceof MagmaClusterSpell spell) {
                explode(player, spell);
            }
            discard();
        }
    }

    public void split(ServerPlayer owner, MagmaClusterSpell spell) {
        explode(owner, spell);
        double startAngle = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            var bomb = IronSpellsEntities.MAGMA_CLUSTER_BOMB.get().create(level());
            if (bomb == null) continue;
            double angle = startAngle + Math.PI * 2 * i / count;
            Vec3 velocity = new Vec3(.34 * Math.cos(angle), .26 + random.nextDouble() * .09, .34 * Math.sin(angle));
            bomb.launch(owner, position().add(0, .15, 0), velocity, damage * .5F, radius * .5F, 0, true);
            level().addFreshEntity(bomb);
        }
        discard();
    }

    private void explode(ServerPlayer owner, MagmaClusterSpell spell) {
        if (isChild()) {
            new FireBomb(level(), owner).impactParticles(getX(), getY(), getZ());
        } else {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(owner, new FieryExplosionParticlesPacket(position(), radius * .7F));
        }
        playSound(SoundEvents.GENERIC_EXPLODE, isChild() ? 2 : 4, isChild() ? 1.2F : .9F);
        if (!(radius > 0) || !(damage > 0)) return;
        var source = spell.explosionDamage(this, owner);
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), LivingEntity::isAlive)) {
            double distance = target.getBoundingBox().getCenter().distanceTo(position());
            if (distance >= radius) continue;
            if (target.hurt(source, damage * (float) (1 - distance / radius))) target.setSecondsOnFire(5);
        }
    }
}
