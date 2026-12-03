package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordMeleeAnimation;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class FlyingSwordFlightPoseMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("TAIL"), remap = false, require = 1)
    private void tnl$swordStance(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                 float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (model instanceof PlayerModel<?> && entity instanceof Player player) {
            float partial = Mth.clamp(ageInTicks - entity.tickCount, 0, 1);
            FlyingSwordFlightAnimation.pose(player, model, partial);
            if (ageInTicks >= entity.tickCount) FlyingSwordMeleeAnimation.pose(player, model, partial);
        }
    }
}
