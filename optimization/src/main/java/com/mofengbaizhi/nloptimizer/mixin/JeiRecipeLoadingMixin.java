package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.LoadingWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.library.recipes.RecipeManagerInternal", remap = false)
abstract class JeiRecipeLoadingMixin {
    @Inject(method = "addRecipe(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Ljava/util/Set;)Lmezz/jei/library/ingredients/RecipeIngredientSupplier;", at = @At("HEAD"), require = 0)
    private void nloptimizer$pollBetweenRecipes(CallbackInfoReturnable<Object> callback) {
        LoadingWindow.poll();
    }
}
