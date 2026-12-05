package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.handler.ModularStaffCastVisual;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class ModularStaffThirdPersonPoseMixin {
    private static final String ARGS = "(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V";

    @Inject(method = {"setupAnim" + ARGS, "m_6973_" + ARGS}, at = @At("TAIL"), remap = false)
    private void tnl$staffPose(LivingEntity entity, float swing, float swingAmount, float age,
                               float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof Player) || age == 0F) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        for (InteractionHand hand : InteractionHand.values()) {
            var frame = ModularStaffCastVisual.sample(entity, hand);
            if (frame == null || frame.weight() <= 0F) continue;
            boolean left = (hand == InteractionHand.MAIN_HAND ? entity.getMainArm()
                    : entity.getMainArm().getOpposite()) == HumanoidArm.LEFT;
            ModelPart arm = left ? model.leftArm : model.rightArm;
            arm.xRot = Mth.lerp(frame.weight(), arm.xRot, -Mth.HALF_PI + pitch * Mth.DEG_TO_RAD * .65F);
            arm.yRot = Mth.lerp(frame.weight(), arm.yRot, yaw * Mth.DEG_TO_RAD * .55F);
            arm.zRot = Mth.lerp(frame.weight(), arm.zRot, left ? -.10F : .10F);
        }
    }
}
