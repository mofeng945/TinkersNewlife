package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexItems;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;
import com.mofengbaizhi.tinkersnewlife.content.modifier.SpellPowerSpecializationModifier;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.item.SpellBook;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.mantle.client.SafeClientAccess;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.helper.TooltipUtil;
import slimeknights.tconstruct.library.tools.item.IModifiableDisplay;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;
import java.util.UUID;

public final class TinkersCodexItem extends SpellBook implements IModifiableDisplay {
    private static final UUID POWER_ID = UUID.fromString("8d02aa41-4bd5-465b-a871-87ed1119e786");
    private static final UUID SCHOOL_ID = UUID.fromString("13260a51-dc64-4aa3-baff-dadcbdf742bd");

    public TinkersCodexItem() {
        super(9, new Properties().stacksTo(1));
    }

    @Override public ToolDefinition getToolDefinition() { return CodexItems.DEFINITION; }
    @Override public ItemStack getRenderTool() { return ToolBuildHandler.buildToolForRendering(this, getToolDefinition()); }
    @Override public Component getName(ItemStack stack) { return TooltipUtil.getDisplayName(stack, getToolDefinition()); }
    @Override
    public void verifyTagAfterLoad(CompoundTag tag) {
        migrateModifiers(tag, ToolStack.TAG_UPGRADES);
        migrateModifiers(tag, ToolStack.TAG_MODIFIERS);
        ToolStack.verifyTag(this, tag, getToolDefinition());
    }

    private static void migrateModifiers(CompoundTag tag, String key) {
        for (Tag value : tag.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) value;
            String replacement = switch (entry.getString("name")) {
                case "tinkersnewlife:codex_binding" -> "tinkersnewlife:binding";
                case "tinkersnewlife:codex_appendix" -> "tinkersnewlife:appendix";
                case "tinkersnewlife:codex_recall" -> "tinkersnewlife:recall";
                case "tinkersnewlife:codex_shorthand" -> "tinkersnewlife:shorthand";
                case "tinkersnewlife:codex_archive" -> "tinkersnewlife:archive";
                case "tinkersnewlife:codex_rhythm" -> "tinkersnewlife:rhythm";
                case "tinkersnewlife:codex_fluency" -> "tinkersnewlife:fluency";
                case "tinkersnewlife:codex_focus" -> "tinkersnewlife:focusing_seal";
                case "tinkersnewlife:codex_resonance" -> "tinkersnewlife:ink_resonance";
                default -> null;
            };
            if (replacement != null) entry.putString("name", replacement);
        }
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        ToolStack.ensureInitialized(stack, getToolDefinition());
        initializeSpellContainer(stack);
    }

    @Override
    public void initializeSpellContainer(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (ToolStack.isInitialized(stack)) CodexCapacity.resize(stack, CodexCapacity.capacity(ToolStack.from(stack)));
        else super.initializeSpellContainer(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isClientSide && entity.tickCount % 20 == 0) initializeSpellContainer(stack);
    }

    @Override
    public void curioTick(SlotContext context, ItemStack stack) {
        if (!context.entity().level().isClientSide && context.entity().tickCount % 20 == 0) initializeSpellContainer(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        TooltipKey key = SafeClientAccess.getTooltipKey();
        TooltipUtil.addInformation(this, stack, level, lines, key, flag);
        if (key != TooltipKey.CONTROL) super.appendHoverText(stack, level, lines, flag);
    }

    @Override
    public List<Component> getStatInformation(IToolStackView tool, Player player, List<Component> lines,
                                              TooltipKey key, TooltipFlag flag) {
        for (FloatToolStat stat : List.of(CodexStats.POWER, CodexStats.COOLDOWN, CodexStats.CAST, CodexStats.SLOTS)) {
            lines.add(stat.formatValue(tool.getStats().get(stat)));
        }
        return TooltipUtil.getDefaultStats(tool, player, lines, key, flag);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext context, UUID uuid, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> attributes = HashMultimap.create(super.getAttributeModifiers(context, uuid, stack));
        if (!"spellbook".equals(context.identifier()) || !ToolStack.isInitialized(stack)) return attributes;
        ToolStack tool = ToolStack.from(stack);
        add(attributes, AttributeRegistry.SPELL_POWER.get(), tool.getStats().get(CodexStats.POWER));
        add(attributes, AttributeRegistry.COOLDOWN_REDUCTION.get(), tool.getStats().get(CodexStats.COOLDOWN));
        add(attributes, AttributeRegistry.CAST_TIME_REDUCTION.get(), tool.getStats().get(CodexStats.CAST));
        if (tool.getModifierLevel(SpellPowerSpecializationModifier.ID) > 0) {
            SpellPowerSpecializationModifier.addSchoolAttributes(tool, SCHOOL_ID, attributes::put);
        }
        return attributes;
    }

    private static void add(Multimap<Attribute, AttributeModifier> attributes, Attribute attribute, float amount) {
        if (amount != 0) attributes.put(attribute, new AttributeModifier(POWER_ID, "tinkersnewlife.tinkers_spellbook",
                amount, AttributeModifier.Operation.MULTIPLY_BASE));
    }
}
