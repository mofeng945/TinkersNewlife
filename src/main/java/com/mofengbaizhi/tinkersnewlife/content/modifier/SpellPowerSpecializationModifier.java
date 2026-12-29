package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.SpellPowerSchools;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.behavior.AttributesModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ModifierRemovalHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class SpellPowerSpecializationModifier extends NoLevelsModifier
        implements AttributesModifierHook, ModifierRemovalHook {
    public static final ModifierId ID = new ModifierId(TinkersNewlife.prefix("spell_power_specialization"));
    private static final ResourceLocation SCHOOL_LEVELS = TinkersNewlife.prefix("spell_power_school_levels");
    public static final List<String> LEGACY_SCHOOLS = List.of(
            "fire", "ice", "lightning", "holy", "ender", "blood", "evocation", "nature", "eldritch");
    private static final int PERCENT_PER_UPGRADE = 5;
    private static final UUID MAIN_HAND_ID = UUID.fromString("b656a070-d24a-436f-9de2-d31f394eabb4");
    private static final UUID OFF_HAND_ID = UUID.fromString("337fb36b-cb5b-4447-bec4-c35abac40a0a");

    @Nullable private final ResourceLocation legacySchool;

    public SpellPowerSpecializationModifier() {
        legacySchool = null;
    }

    public SpellPowerSpecializationModifier(String legacySchool) {
        this.legacySchool = new ResourceLocation("irons_spellbooks", legacySchool);
    }

    public static ModifierId legacyId(String school) {
        return new ModifierId(TinkersNewlife.prefix("spell_power_specialization_" + school));
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.ATTRIBUTES, ModifierHooks.REMOVE);
    }

    @Override
    public void addAttributes(IToolStackView tool, ModifierEntry modifier, EquipmentSlot slot,
                              BiConsumer<Attribute, AttributeModifier> attributes) {
        if (tool.isBroken() || !(tool.getItem() instanceof ModularStaffItem)
                || (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND)
                || !IntegrationLoader.isIronSpells()) return;
        CompoundTag levels = legacySchool == null ? schoolLevels(tool) : new CompoundTag();
        if (legacySchool != null) levels.putInt(legacySchool.toString(), modifier.getLevel());
        UUID id = slot == EquipmentSlot.MAINHAND ? MAIN_HAND_ID : OFF_HAND_ID;
        SpellPowerSchools.addAttributes(levels, id, PERCENT_PER_UPGRADE / 100.0, attributes);
    }

    public static void addSchoolAttributes(IToolStackView tool, UUID id, BiConsumer<Attribute, AttributeModifier> attributes) {
        SpellPowerSchools.addAttributes(schoolLevels(tool), id, PERCENT_PER_UPGRADE / 100.0, attributes);
    }

    private static CompoundTag schoolLevels(IToolStackView tool) {
        return tool.getPersistentData().get(SCHOOL_LEVELS, CompoundTag::getCompound);
    }

    public static void addSchoolLevel(ToolStack tool, ResourceLocation school) {
        CompoundTag levels = schoolLevels(tool).copy();
        String key = school.toString();
        levels.putInt(key, levels.getInt(key) + 1);
        tool.getPersistentData().put(SCHOOL_LEVELS, levels);
        tool.addModifier(ID, 1);
    }

    public static boolean migrateLegacy(ToolStack tool) {
        CompoundTag levels = null;
        int migrated = 0;
        for (String school : LEGACY_SCHOOLS) {
            ModifierId old = legacyId(school);
            int level = tool.getUpgrades().getLevel(old);
            if (level <= 0) continue;
            if (levels == null) levels = schoolLevels(tool).copy();
            String key = "irons_spellbooks:" + school;
            levels.putInt(key, levels.getInt(key) + level);
            tool.removeModifier(old, level);
            migrated += level;
        }
        if (levels == null) return false;
        tool.getPersistentData().put(SCHOOL_LEVELS, levels);
        tool.addModifier(ID, migrated);
        return true;
    }

    @Override
    @Nullable
    public Component onRemoved(IToolStackView tool, Modifier modifier) {
        if (legacySchool == null) tool.getPersistentData().remove(SCHOOL_LEVELS);
        return null;
    }
}
