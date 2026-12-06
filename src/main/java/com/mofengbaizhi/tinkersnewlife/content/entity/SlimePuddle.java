package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.nbt.CompoundTag;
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

    public SlimePuddle(EntityType<? extends SlimePuddle> type, Level level) { super(type, level); }

    static void spawn(ServerLevel world, Vec3 point) {
        SlimePuddle puddle = ModEntities.SLIME_PUDDLE.get().create(world);
        if (puddle == null) return;
        Vec3 start = point.add(0, .06, 0);
        var ground = world.clip(new ClipContext(start, point.subtract(0, 4, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, puddle));
        Vec3 floor = ground.getType() == HitResult.Type.BLOCK ? ground.getLocation() : point;
        puddle.setPos(floor.x, floor.y + .018, floor.z);
        world.addFreshEntity(puddle);
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount >= LIFETIME) discard();
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
