package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class FlyingSwordFlightBodyMixin {
    @Inject(method = {"setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            "m_7523_(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"},
            at = @At("TAIL"), remap = false, require = 1)
    private void tnl$sidewaysStance(AbstractClientPlayer player, PoseStack pose, float ageInTicks,
                                    float bodyYaw, float partial, CallbackInfo ci) {
        pose.mulPose(Axis.YP.rotationDegrees(FlyingSwordFlightAnimation.bodyTurn(player, bodyYaw, partial)));
    }
}
