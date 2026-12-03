package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class YoYoArmPoseMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("TAIL"), remap = false)
    private void tnl$poseYoYoArm(LivingEntity entity, float swing, float amount, float age,
                                 float headYaw, float headPitch, CallbackInfo ci) {
        if (age == 0 || !(entity instanceof Player player)) return;
        YoYoEntity attack = YoYoEntity.findAttack(player);
        if (attack == null) return;
        var model = (HumanoidModel<?>) (Object) this;
        boolean right = attack.arm(player) == HumanoidArm.RIGHT;
        var arm = right ? model.rightArm : model.leftArm;
        float partial = Mth.clamp(age - player.tickCount, 0F, 1F);
        arm.xRot = attack.armPitch(partial) + attack.aimPitch() * Mth.DEG_TO_RAD;
        arm.yRot = attack.armYaw(partial)
                + Mth.wrapDegrees(attack.aimYaw() - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;
        arm.zRot = 0;
    }
}
