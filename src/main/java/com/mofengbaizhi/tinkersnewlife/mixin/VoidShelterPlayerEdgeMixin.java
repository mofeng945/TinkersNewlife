package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.modifier.VoidShelterModifier;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class VoidShelterPlayerEdgeMixin {
    /** Edge protection must also recognize the wearer's virtual floor as support when sneaking. */
    @Inject(method = {"maybeBackOffFromEdge", "m_5763_"}, at = @At("HEAD"), cancellable = true,
            remap = false, require = 1)
    private void tnl$allowSneakingOnVoidFloor(Vec3 movement, MoverType type, CallbackInfoReturnable<Vec3> cir) {
        Player player = (Player) (Object) this;
        double clearance = player.getBoundingBox().minY - player.level().getMinBuildHeight();
        if (clearance >= -1.0E-7D && clearance <= 1.0E-7D && VoidShelterModifier.hasFloor(player)) {
            cir.setReturnValue(movement);
        }
    }
}
