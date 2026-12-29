package com.mofengbaizhi.tinkersnewlife.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.tools.item.RepairKitItem;

@Mixin(value = RepairKitItem.class, remap = false)
abstract class RepairKitMaterialMixin {
    @Inject(method = "canUseMaterial", at = @At("HEAD"), cancellable = true)
    private void tnl$excludeVenom(MaterialId material, CallbackInfoReturnable<Boolean> result) {
        if ("tconstruct:venom".equals(material.toString())) result.setReturnValue(false);
    }
}
