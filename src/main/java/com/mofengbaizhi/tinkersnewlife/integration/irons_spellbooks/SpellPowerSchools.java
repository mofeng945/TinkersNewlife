package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.modifier.SpellPowerSpecializationModifier;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class SpellPowerSchools {
    // SchoolType#getPowerFor exposes the computed value, but the attribute supplier is private.
    private static final Field POWER_ATTRIBUTE = findPowerAttribute();

    private static Field findPowerAttribute() {
        try {
            return ObfuscationReflectionHelper.findField(SchoolType.class, "powerAttribute");
        } catch (ObfuscationReflectionHelper.UnableToFindFieldException exception) {
            TinkersNewlife.LOGGER.warn("Cannot resolve spell school attributes. Specialization recipes disabled.", exception);
            return null;
        }
    }

    private SpellPowerSchools() {}

    public static Map<ResourceLocation, JsonElement> addRecipes(Map<ResourceLocation, JsonElement> recipes,
                                                               ICondition.IContext context) {
        Map<ResourceLocation, JsonElement> expanded = new LinkedHashMap<>(recipes);
        SchoolRegistry.REGISTRY.get().getValues().stream()
                .filter(school -> school.getFocus() != null && !context.getTag(school.getFocus()).isEmpty())
                .filter(school -> powerAttribute(school) != null)
                .sorted(Comparator.comparing(school -> school.getId().toString()))
                .forEach(school -> {
                    ResourceLocation id = school.getId();
                    ResourceLocation recipeId = TinkersNewlife.prefix(
                            "modifiers/spell_power_specialization/" + id.getNamespace() + "/" + id.getPath());
                    expanded.putIfAbsent(recipeId, recipe(school));
                });
        return expanded;
    }

    private static JsonObject recipe(SchoolType school) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "tinkersnewlife:spell_power_specialization");
        recipe.addProperty("result", SpellPowerSpecializationModifier.ID.toString());
        recipe.addProperty("school", school.getId().toString());
        recipe.addProperty("allow_crystal", false);
        JsonArray inputs = new JsonArray();
        inputs.add(ingredient("item", "irons_spellbooks:hogskin"));
        inputs.add(ingredient("item", "minecraft:paper"));
        inputs.add(ingredient("item", "minecraft:writable_book"));
        inputs.add(ingredient("tag", school.getFocus().location().toString()));
        recipe.add("inputs", inputs);
        JsonArray tools = new JsonArray();
        tools.add(ingredient("item", "tinkersnewlife:modular_staff"));
        tools.add(ingredient("item", "tinkersnewlife:tinkers_spellbook"));
        recipe.add("tools", tools);
        JsonObject slots = new JsonObject();
        slots.addProperty("upgrades", 1);
        recipe.add("slots", slots);
        return recipe;
    }

    private static JsonObject ingredient(String kind, String id) {
        JsonObject ingredient = new JsonObject();
        ingredient.addProperty(kind, id);
        return ingredient;
    }

    public static void addAttributes(CompoundTag levels, UUID id, double perLevel,
                                     BiConsumer<Attribute, AttributeModifier> attributes) {
        Map<Attribute, Integer> totals = new LinkedHashMap<>();
        for (String key : levels.getAllKeys()) {
            ResourceLocation schoolId = ResourceLocation.tryParse(key);
            int level = levels.getInt(key);
            if (schoolId == null || level <= 0) continue;
            SchoolType school = SchoolRegistry.REGISTRY.get().getValue(schoolId);
            if (school == null) continue;
            Attribute power = powerAttribute(school);
            if (power != null) totals.merge(power, level, Integer::sum);
        }
        totals.forEach((attribute, level) -> attributes.accept(attribute,
                new AttributeModifier(id, "tinkersnewlife.spell_power_specialization",
                        level * perLevel, AttributeModifier.Operation.MULTIPLY_BASE)));
    }

    private static Attribute powerAttribute(SchoolType school) {
        if (POWER_ATTRIBUTE == null) return null;
        try {
            Object value = POWER_ATTRIBUTE.get(school);
            if (value instanceof Supplier<?> supplier && supplier.get() instanceof Attribute attribute) return attribute;
        } catch (IllegalAccessException | IllegalStateException | NullPointerException exception) {
            TinkersNewlife.LOGGER.debug("Spell power unavailable for {}", school.getId(), exception);
        }
        return null;
    }
}
