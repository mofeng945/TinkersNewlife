package com.mofengbaizhi.tinkersnewlife.mixin;

import com.google.gson.JsonElement;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.SpellPowerSchools;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.common.crafting.conditions.ICondition;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

@Mixin(RecipeManager.class)
abstract class SpellPowerRecipesMixin {
    @Shadow(remap = false) @Final private ICondition.IContext context;

    @ModifyVariable(method = {
            "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            "m_5787_(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V"
    }, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1, remap = false)
    private Map<ResourceLocation, JsonElement> tnl$addSchoolRecipes(Map<ResourceLocation, JsonElement> recipes) {
        return IntegrationLoader.isIronSpells() ? SpellPowerSchools.addRecipes(recipes, context) : recipes;
    }
}
