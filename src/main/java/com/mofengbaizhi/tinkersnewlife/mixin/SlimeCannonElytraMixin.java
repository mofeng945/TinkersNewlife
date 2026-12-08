package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ElytraModel.class)
abstract class SlimeCannonElytraMixin {
    @Shadow(remap = false, aliases = "f_102533_") @Final private ModelPart leftWing;
    @Shadow(remap = false, aliases = "f_102532_") @Final private ModelPart rightWing;

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("RETURN"), remap = false, require = 1)
    private void tnl$spreadCannonWings(LivingEntity player, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!(player.getVehicle() instanceof SlimeCannon cannon) || !cannon.gliding()) return;
        leftWing.xRot = rightWing.xRot = .35F;
        leftWing.yRot = rightWing.yRot = 0;
        leftWing.zRot = -.85F;
        rightWing.zRot = .85F;
    }
}
