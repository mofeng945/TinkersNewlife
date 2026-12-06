package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class SlimePuddle extends Entity {
    public static final int LIFETIME = 25;
    private static final EntityDataAccessor<Boolean> ATTACHED =
            SynchedEntityData.defineId(SlimePuddle.class, EntityDataSerializers.BOOLEAN);
    private Entity target;
    private Vec3 localOffset;
    private float localYaw;

    public SlimePuddle(EntityType<? extends SlimePuddle> type, Level level) { super(type, level); }

    static void spawn(ServerLevel world, Vec3 point, Entity target, Vec3 motion) {
        SlimePuddle puddle = ModEntities.SLIME_PUDDLE.get().create(world);
        if (puddle == null) return;
        if (target != null) {
            puddle.target = target;
            float yaw = target instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot : target.getYRot();
            Vec3 outward = new Vec3(-motion.x, 0, -motion.z).normalize();
            if (outward.lengthSqr() < 1E-8) outward = Vec3.directionFromRotation(0, yaw);
            point = point.add(outward.scale(.035));
            puddle.localOffset = point.subtract(target.position()).yRot((float) Math.toRadians(yaw));
            puddle.localYaw = (float) Math.toDegrees(Math.atan2(outward.x, outward.z)) - yaw;
            puddle.entityData.set(ATTACHED, true);
            puddle.moveTo(point.x, point.y, point.z, puddle.localYaw + yaw, 0);
            world.addFreshEntity(puddle);
            return;
        }
        Vec3 start = point.add(0, .06, 0);
        var ground = world.clip(new ClipContext(start, point.subtract(0, 4, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, puddle));
        Vec3 floor = ground.getType() == HitResult.Type.BLOCK ? ground.getLocation() : point;
        puddle.setPos(floor.x, floor.y + .018, floor.z);
        world.addFreshEntity(puddle);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (tickCount >= LIFETIME || target != null && target.isRemoved()) {
            discard();
        } else if (target != null) {
            float yaw = target instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot : target.getYRot();
            Vec3 point = target.position().add(localOffset.yRot((float) Math.toRadians(-yaw)));
            setPos(point.x, point.y, point.z);
            setYRot(localYaw + yaw);
        }
    }

    public boolean attached() { return entityData.get(ATTACHED); }
    @Override protected void defineSynchedData() { entityData.define(ATTACHED, false); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
