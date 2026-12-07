package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.util.Utils", remap = false)
abstract class SlimeTrapCounterspellMixin {
    @Inject(method = "validAntiMagicTarget", at = @At("RETURN"), cancellable = true)
    private static void tnl$allowTrappedTargets(Entity target, CallbackInfoReturnable<Boolean> result) {
        if (!target.isSpectator() && (target instanceof SlimeTrap || target.getVehicle() instanceof SlimeTrap)) result.setReturnValue(true);
    }
}
