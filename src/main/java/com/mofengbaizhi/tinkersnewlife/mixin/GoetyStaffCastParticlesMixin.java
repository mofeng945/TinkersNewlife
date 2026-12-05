package com.mofengbaizhi.tinkersnewlife.mixin;

import com.Polarice3.Goety.api.magic.ISpell;
import com.Polarice3.Goety.common.items.magic.DarkWand;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mofengbaizhi.tinkersnewlife.client.handler.ModularStaffCastPose;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.Polarice3.Goety.common.items.magic.DarkWand", remap = false)
abstract class GoetyStaffCastParticlesMixin {
    @WrapOperation(method = {"onUseTick", "m_5929_"}, at = @At(value = "INVOKE",
            target = "Lcom/Polarice3/Goety/common/items/magic/DarkWand;useParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lcom/Polarice3/Goety/api/magic/ISpell;)V"),
            remap = false, require = 0)
    private void tnl$replaceLocalChargeParticles(DarkWand wand, Level level, LivingEntity caster,
                                                  ItemStack stack, ISpell spell, Operation<Void> original) {
        Minecraft mc = Minecraft.getInstance();
        if (level.isClientSide && caster == mc.player && mc.getCameraEntity() == caster
                && mc.options.getCameraType().isFirstPerson() && ModularStaffCastPose.isCastingStaff(stack)) return;
        original.call(wand, level, caster, stack, spell);
    }
}
