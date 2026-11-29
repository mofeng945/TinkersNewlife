package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.modifier.VoidShelterModifier;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class VoidShelterArmorLayerMixin {
    @Inject(method = {"renderArmorPiece", "m_117118_"}, at = @At("HEAD"), cancellable = true,
            remap = false, require = 1)
    private void tnl$hideEtheriumArmor(PoseStack pose, MultiBufferSource buffer, LivingEntity wearer,
                                       EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        if (VoidShelterModifier.hidesArmor(wearer, slot)) ci.cancel();
    }
}
