package com.mofengbaizhi.tinkersnewlife.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

@Mixin(ShulkerBullet.class)
public interface VoidShelterShulkerBulletMixin {
    @Accessor("finalTarget") void tnl$setTarget(Entity target);
    @Accessor("targetId") void tnl$setTargetId(UUID targetId);
    @Accessor("targetDeltaX") void tnl$setTargetDeltaX(double x);
    @Accessor("targetDeltaY") void tnl$setTargetDeltaY(double y);
    @Accessor("targetDeltaZ") void tnl$setTargetDeltaZ(double z);
}
