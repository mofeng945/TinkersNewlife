package com.mofengbaizhi.tinkersnewlife.content.recipe;

import com.mofengbaizhi.tinkersnewlife.content.ModRecipeSerializers;
import com.mofengbaizhi.tinkersnewlife.content.modifier.SpellPowerSpecializationModifier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.primitive.StringLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.mantle.recipe.ingredient.SizedIngredient;
import slimeknights.tconstruct.library.json.IntRange;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.modifiers.adding.ModifierRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.tools.SlotType.SlotCount;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.List;

public final class SpellPowerSpecializationRecipe extends ModifierRecipe {
    public static final RecordLoadable<SpellPowerSpecializationRecipe> LOADER = RecordLoadable.create(
            ContextKey.ID.requiredField(), INPUTS_FIELD, TOOLS_FIELD, MAX_TOOL_SIZE_FIELD,
            RESULT_FIELD, LEVEL_FIELD, SLOTS_FIELD, ALLOW_CRYSTAL_FIELD, CHECK_TRAIT_LEVEL_FIELD,
            StringLoadable.DEFAULT.requiredField("school", recipe -> recipe.school.toString()),
            SpellPowerSpecializationRecipe::new);

    private final ResourceLocation school;

    private SpellPowerSpecializationRecipe(ResourceLocation id, List<SizedIngredient> inputs, Ingredient tools,
                                           int maxToolSize, ModifierId result, IntRange level, SlotCount slots,
                                           boolean allowCrystal, boolean checkTraitLevel, String school) {
        super(id, inputs, tools, maxToolSize, result, level, slots, allowCrystal, checkTraitLevel);
        this.school = new ResourceLocation(school);
    }

    @Override
    public RecipeResult<LazyToolStack> getValidatedResult(ITinkerStationContainer inventory, RegistryAccess registries) {
        ToolStack tool = inventory.getTinkerable().copy();
        SpellPowerSpecializationModifier.migrateLegacy(tool);
        Component error = validatePrerequisites(tool);
        if (error != null) return RecipeResult.failure(error);

        SlotCount slots = getSlots();
        if (slots != null) tool.getPersistentData().addSlots(slots.type(), -slots.count());
        SpellPowerSpecializationModifier.addSchoolLevel(tool, school);
        error = tool.tryValidate();
        return error == null ? success(tool, inventory) : RecipeResult.failure(error);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SPELL_POWER_SPECIALIZATION.get();
    }
}
