package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.AttributesModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class SpellPowerSpecializationModifier extends NoLevelsModifier implements AttributesModifierHook {
    public static final List<String> SCHOOLS = List.of(
            "fire", "ice", "lightning", "holy", "ender", "blood", "evocation", "nature", "eldritch");
    private static final int PERCENT_PER_UPGRADE = 5;
    private static final UUID MAIN_HAND_ID = UUID.fromString("b656a070-d24a-436f-9de2-d31f394eabb4");
    private static final UUID OFF_HAND_ID = UUID.fromString("337fb36b-cb5b-4447-bec4-c35abac40a0a");

    private final ResourceLocation attributeId;

    public SpellPowerSpecializationModifier(String school) {
        attributeId = new ResourceLocation("irons_spellbooks", school + "_spell_power");
    }

    public static String modifierName(String school) {
        return "spell_power_specialization_" + school;
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.ATTRIBUTES);
    }

    @Override
    public void addAttributes(IToolStackView tool, ModifierEntry modifier, EquipmentSlot slot,
                              BiConsumer<Attribute, AttributeModifier> attributes) {
        if (tool.isBroken() || !(tool.getItem() instanceof ModularStaffItem)
                || (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND)) return;
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(attributeId);
        if (attribute == null) return;
        UUID id = slot == EquipmentSlot.MAINHAND ? MAIN_HAND_ID : OFF_HAND_ID;
        attributes.accept(attribute, new AttributeModifier(id, "tinkersnewlife.spell_power_specialization",
                modifier.getLevel() * PERCENT_PER_UPGRADE / 100.0, AttributeModifier.Operation.MULTIPLY_BASE));
    }
}
