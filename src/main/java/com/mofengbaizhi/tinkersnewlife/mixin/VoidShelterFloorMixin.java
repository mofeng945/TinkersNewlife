package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.modifier.VoidShelterModifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class VoidShelterFloorMixin {
    /** Clamp a downward crossing before collision; Entity.move retains the original Y for on-ground/fall handling. */
    @ModifyVariable(method = {"collideBoundingBox", "m_198894_"}, at = @At("HEAD"), argsOnly = true,
            ordinal = 0, remap = false, require = 1)
    private static Vec3 tnl$voidShelterFloor(Vec3 movement, Entity entity, Vec3 originalMovement, AABB box, Level level) {
        double clearance = box.minY - level.getMinBuildHeight();
        if (movement.y < 0 && clearance >= -1.0E-7D && movement.y < -clearance
                && entity instanceof LivingEntity living && VoidShelterModifier.hasFloor(living)) {
            return new Vec3(movement.x, -Math.max(0D, clearance), movement.z);
        }
        return movement;
    }
}
