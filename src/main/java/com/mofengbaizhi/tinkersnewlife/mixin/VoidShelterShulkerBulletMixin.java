package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.modifier.VoidShelterModifier.ReflectedHomingProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.UUID;

@Mixin(ShulkerBullet.class)
public abstract class VoidShelterShulkerBulletMixin implements ReflectedHomingProjectile {
    @Shadow(aliases = "f_37312_", remap = false) private Entity finalTarget;
    @Shadow(aliases = "f_37311_", remap = false) private UUID targetId;
    @Shadow(aliases = "f_37315_", remap = false) private double targetDeltaX;
    @Shadow(aliases = "f_37316_", remap = false) private double targetDeltaY;
    @Shadow(aliases = "f_37317_", remap = false) private double targetDeltaZ;

    @Override
    public void tnl$voidShelterRetarget(Entity target, Vec3 velocity) {
        finalTarget = target;
        targetId = null;
        targetDeltaX = velocity.x;
        targetDeltaY = velocity.y;
        targetDeltaZ = velocity.z;
    }
}
