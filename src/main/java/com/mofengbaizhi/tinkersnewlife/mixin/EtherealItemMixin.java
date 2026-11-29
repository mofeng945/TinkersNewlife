package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.modifier.EtherealModifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
abstract class EtherealItemMixin {
    @Inject(method = {"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"}, at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void tnl$protectEthereal(DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if ((source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.CACTUS))
                && EtherealModifier.active(((ItemEntity)(Object)this).getItem())) cir.setReturnValue(false);
    }
}
