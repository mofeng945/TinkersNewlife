package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffAnimation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class DragonStaffArmPoseMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("TAIL"), remap = false)
    private void tinkersnewlife$staffArm(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                       float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        float partial = Mth.clamp(ageInTicks - entity.tickCount, 0, 1);
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (model instanceof net.minecraft.client.model.PlayerModel<?>
                && entity instanceof net.minecraft.world.entity.player.Player player
                && DragonManualThinking.isActive(player)) {
            DragonManualThinking.pose(player, model, partial);
            return;
        }
        var frame = DragonStaffAnimation.frame(entity, partial);
        if (frame == null) return;
        DragonStaffAnimation.thirdPersonArm(entity, entity.getMainArm() == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, frame);
    }
}
