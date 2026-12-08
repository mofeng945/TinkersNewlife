package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.handler.SlimeCannonClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Camera.class)
abstract class SlimeCannonCameraMixin {
    @ModifyConstant(method = {"setup", "m_90575_"}, constant = @Constant(doubleValue = 4D), remap = false, require = 1)
    private double tnl$cannonCameraDistance(double distance) {
        return SlimeCannonClient.zoom(((Camera) (Object) this).getEntity(), distance);
    }
}
