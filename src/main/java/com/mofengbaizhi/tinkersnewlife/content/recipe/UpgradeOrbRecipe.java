package com.mofengbaizhi.tinkersnewlife.content.recipe;

import com.mofengbaizhi.tinkersnewlife.content.ModRecipeSerializers;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.IronSpellsOrbUpgrade;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;

public record UpgradeOrbRecipe(ResourceLocation id) implements ITinkerStationRecipe {
    public static final RecordLoadable<UpgradeOrbRecipe> LOADER =
            RecordLoadable.create(ContextKey.ID.requiredField(), UpgradeOrbRecipe::new);

    @Override
    public boolean matches(ITinkerStationContainer inventory, Level level) {
        return !findOrb(inventory).isEmpty();
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer inventory, RegistryAccess registries) {
        ItemStack orb = findOrb(inventory);
        if (orb.isEmpty()) return RecipeResult.pass();
        ItemStack upgraded = IronSpellsOrbUpgrade.apply(inventory.getTinkerableStack(), orb, registries);
        return upgraded.isEmpty() ? RecipeResult.pass() : LazyToolStack.success(upgraded);
    }

    private static ItemStack findOrb(ITinkerStationContainer inventory) {
        if (!IntegrationLoader.isIronSpells() || !inventory.getTinkerableStack().is(TinkerTags.Items.MODIFIABLE)) {
            return ItemStack.EMPTY;
        }

        // The station recipe consumes one item from each populated input slot.
        ItemStack orb = ItemStack.EMPTY;
        for (int slot = 0; slot < inventory.getInputCount(); slot++) {
            ItemStack input = inventory.getInput(slot);
            if (input.isEmpty()) continue;
            if (!orb.isEmpty() || !IronSpellsOrbUpgrade.isOrb(input)) return ItemStack.EMPTY;
            orb = input;
        }
        return orb;
    }

    @Override
    public int shrinkToolSlotBy() {
        return 1;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.UPGRADE_ORB.get();
    }
}
