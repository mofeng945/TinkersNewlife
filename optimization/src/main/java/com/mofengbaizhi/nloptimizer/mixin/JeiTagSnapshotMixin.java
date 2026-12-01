package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.JeiTagSnapshots;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "mezz.jei.common.ingredients.itemStacks.NormalizedTypedItemStack", remap = false)
abstract class JeiTagSnapshotMixin {
    @Redirect(method = "<init>(Lnet/minecraft/core/Holder;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At(value = "INVOKE", target = "Lmezz/jei/common/ingredients/itemStacks/NormalizedTypedItemStack;copyTag(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;"), require = 0)
    private CompoundTag nloptimizer$sharePrivateTagSnapshot(CompoundTag tag) {
        return JeiTagSnapshots.copy(tag);
    }
}
