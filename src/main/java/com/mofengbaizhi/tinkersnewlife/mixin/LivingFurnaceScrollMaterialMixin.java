package com.mofengbaizhi.tinkersnewlife.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu$2", remap = false)
abstract class LivingFurnaceScrollMaterialMixin {
    @Inject(method = {"mayPlace", "m_5857_"}, at = @At("HEAD"), cancellable = true)
    private void tnl$acceptSilkyCloth(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (new ResourceLocation("tconstruct", "silky_cloth").equals(ForgeRegistries.ITEMS.getKey(stack.getItem()))) {
            cir.setReturnValue(true);
        }
    }
}
