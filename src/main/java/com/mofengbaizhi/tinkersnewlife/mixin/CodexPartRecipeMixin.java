package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;
import slimeknights.tconstruct.tables.recipe.TinkerStationPartSwapping;

@Mixin(value = {ToolBuildingRecipe.class, TinkerStationPartSwapping.class}, remap = false)
abstract class CodexPartRecipeMixin {
    @Inject(method = "matches(Lslimeknights/tconstruct/library/recipe/tinkerstation/ITinkerStationContainer;Lnet/minecraft/world/level/Level;)Z",
            at = @At("RETURN"), cancellable = true)
    private void tnl$checkCodexParts(ITinkerStationContainer inventory, Level level, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ()) return;
        for (int i = 0; i < inventory.getInputCount(); i++) {
            ItemStack input = inventory.getInput(i);
            if (!(input.getItem() instanceof ToolPartItem part) || !CodexStats.isBookPart(part.getStatType())) continue;
            var material = part.getMaterial(input);
            if (material == null || !part.canUseMaterial(material.getId())) {
                result.setReturnValue(false);
                return;
            }
        }
    }
}
