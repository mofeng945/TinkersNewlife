package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class FlyingSwordFlightToggleMixin {
    @Inject(method = {"onUpdateAbilities()V", "m_6885_()V"}, at = @At("HEAD"), remap = false, cancellable = true, require = 1)
    private void tnl$mountSword(CallbackInfo ci) {
        if (FlyingSwordFlightAnimation.changeFlight((LocalPlayer) (Object) this)) ci.cancel();
    }
}
