package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.handler.SlimeCannonClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class SlimeCannonCameraMixin {
    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V"),
            index = 1, remap = false)
    private double tnl$raiseCannonAim(double height) {
        return SlimeCannonClient.cameraHeight(((Camera) (Object) this).getEntity(), height);
    }

    @ModifyArg(method = "m_90575_", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;m_90584_(DDD)V"),
            index = 1, remap = false)
    private double tnl$raiseCannonAimSrg(double height) {
        return tnl$raiseCannonAim(height);
    }

    // Scale the requested distance before collision checks, even when another mod replaces the default zoom.
    @ModifyVariable(method = {"getMaxZoom(D)D", "m_90566_(D)D"}, at = @At("HEAD"),
            argsOnly = true, index = 1, remap = false, require = 0)
    private double tnl$cannonCameraDistance(double distance) {
        return SlimeCannonClient.zoom(((Camera) (Object) this).getEntity(), distance);
    }
}
