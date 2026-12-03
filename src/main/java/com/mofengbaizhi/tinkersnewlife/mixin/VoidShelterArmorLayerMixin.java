package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorModel;
import com.mofengbaizhi.tinkersnewlife.content.item.ConstructedBlueprintItem;
import com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem;
import com.mofengbaizhi.tinkersnewlife.content.modifier.VoidShelterModifier;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class VoidShelterArmorLayerMixin
        extends RenderLayer<LivingEntity, HumanoidModel<LivingEntity>> {
    protected VoidShelterArmorLayerMixin(RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> parent) {
        super(parent);
    }

    @Inject(method = {"renderArmorPiece", "m_117118_"}, at = @At("HEAD"), cancellable = true,
            remap = false, require = 1)
    private void tnl$renderArmorPiece(PoseStack pose, MultiBufferSource buffer, LivingEntity wearer,
                                       EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        if (VoidShelterModifier.hidesArmor(wearer, slot)) {
            ci.cancel();
            return;
        }
        var stack = ConstructedBlueprintItem.forArmorRender(wearer.getItemBySlot(slot));
        if (!(stack.getItem() instanceof WizardArmorItem armor) || armor.getEquipmentSlot() != slot) return;
        var armorModel = IClientItemExtensions.of(stack).getHumanoidArmorModel(wearer, stack, slot, model);
        if (!(armorModel instanceof WizardArmorModel wizard)) return;

        var parent = getParentModel();
        wizard.head.copyFrom(parent.head);
        wizard.hat.copyFrom(parent.hat);
        wizard.body.copyFrom(parent.body);
        wizard.leftArm.copyFrom(parent.leftArm);
        wizard.rightArm.copyFrom(parent.rightArm);
        wizard.leftLeg.copyFrom(parent.leftLeg);
        wizard.rightLeg.copyFrom(parent.rightLeg);
        wizard.renderMulti(pose, buffer, light, OverlayTexture.NO_OVERLAY, stack, slot);
        ci.cancel();
    }
}
