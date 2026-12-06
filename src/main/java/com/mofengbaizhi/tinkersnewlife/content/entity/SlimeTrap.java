package com.mofengbaizhi.tinkersnewlife.content.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

import java.util.UUID;

public final class SlimeTrap extends Entity implements io.redspace.ironsspellbooks.entity.mobs.AntiMagicSusceptible {
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(SlimeTrap.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TOTAL =
            SynchedEntityData.defineId(SlimeTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEFT =
            SynchedEntityData.defineId(SlimeTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CAMOUFLAGE =
            SynchedEntityData.defineId(SlimeTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<java.util.Optional<UUID>> OWNER =
            SynchedEntityData.defineId(SlimeTrap.class, EntityDataSerializers.OPTIONAL_UUID);
    private UUID owner;
    private BlockPos support;
    private int duration;
    private int struggleTicks;
    private long lastStruggle = Long.MIN_VALUE;

    public SlimeTrap(EntityType<? extends SlimeTrap> type, Level level) { super(type, level); }

    public void initialize(ServerPlayer player, BlockPos support, float width, int duration, int struggleTicks) {
        owner = player.getUUID();
        entityData.set(OWNER, java.util.Optional.of(owner));
        this.support = support;
        this.duration = duration;
        this.struggleTicks = struggleTicks;
        entityData.set(WIDTH, width);
        entityData.set(CAMOUFLAGE, Block.getId(level().getBlockState(support)));
    }

    public boolean ownedBy(Entity player) { return entityData.get(OWNER).filter(player.getUUID()::equals).isPresent(); }
    public boolean attachedTo(BlockPos pos) {
        return pos.equals(support) || level().isClientSide && pos.equals(BlockPos.containing(getX(), getY() - .01, getZ()));
    }
    public float width() { return entityData.get(WIDTH); }
    public int camouflage() { return entityData.get(CAMOUFLAGE); }
    public boolean sprung() { return entityData.get(TOTAL) > 0; }
    public float progress() { return sprung() ? 1F - (float) entityData.get(LEFT) / entityData.get(TOTAL) : 0; }
    private int springAge;
    public int springAge() { return springAge; }

    @Override protected void defineSynchedData() {
        entityData.define(WIDTH, .8F);
        entityData.define(TOTAL, 0);
        entityData.define(LEFT, 0);
        entityData.define(CAMOUFLAGE, 0);
        entityData.define(OWNER, java.util.Optional.empty());
    }

    @Override public boolean isPickable() { return true; }

    @Override
    public void onAntiMagic(io.redspace.ironsspellbooks.api.magic.MagicData casterData) {
        if (!level().isClientSide) discard();
    }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return entityData == null ? super.getDimensions(pose) : EntityDimensions.fixed(width(), .16F);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key)) refreshDimensions();
    }
    @Override public boolean isPushable() { return false; }
    @Override public double getPassengersRidingOffset() { return .07; }

    public static void preventDismount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof SlimeTrap trap
                && !trap.isRemoved() && event.getEntityMounting().isAlive()) event.setCanceled(true);
    }

    @Override public void tick() {
        super.tick();
        if (sprung()) springAge++;
        if (level().isClientSide) return;
        if (support == null || level().getBlockState(support).getCollisionShape(level(), support).isEmpty()) {
            discard();
            return;
        }
        if (sprung()) {
            if (getFirstPassenger() == null || !getFirstPassenger().isAlive()) discard();
            else elapse(1);
            return;
        }
        double half = width() / 2;
        AABB area = new AABB(getX() - half, getY() - .08, getZ() - half,
                getX() + half, getY() + .18, getZ() + half);
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && e.onGround() && !e.isSpectator() && !e.isPassenger() && !e.isVehicle() && !ownedBy(e))) {
            AABB box = target.getBoundingBox();
            if (box.getXsize() >= width() || box.getZsize() >= width()
                    || Math.abs(box.minY - getY()) > .18 || !target.startRiding(this, true)) continue;
            entityData.set(TOTAL, duration);
            entityData.set(LEFT, duration);
            playSound(SoundEvents.SLIME_SQUISH, 1, .8F);
            break;
        }
    }

    public void struggle(ServerPlayer player) {
        long now = level().getGameTime();
        if (!sprung() || getFirstPassenger() != player || lastStruggle == now) return;
        lastStruggle = now;
        elapse(struggleTicks);
    }

    private void elapse(int ticks) {
        int left = Math.max(0, entityData.get(LEFT) - ticks);
        entityData.set(LEFT, left);
        if (left == 0) discard();
    }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        ejectPassengers();
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        if (support != null) tag.putLong("Support", support.asLong());
        tag.putFloat("Width", width());
        tag.putInt("Camouflage", camouflage());
        tag.putInt("Duration", duration);
        tag.putInt("Struggle", struggleTicks);
        tag.putInt("Total", entityData.get(TOTAL));
        tag.putInt("Left", entityData.get(LEFT));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        entityData.set(OWNER, java.util.Optional.ofNullable(owner));
        support = tag.contains("Support") ? BlockPos.of(tag.getLong("Support")) : null;
        duration = Math.max(1, tag.getInt("Duration"));
        struggleTicks = tag.getInt("Struggle");
        entityData.set(WIDTH, tag.getFloat("Width"));
        entityData.set(CAMOUFLAGE, tag.getInt("Camouflage"));
        entityData.set(TOTAL, tag.getInt("Total"));
        entityData.set(LEFT, tag.getInt("Left"));
    }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
}
