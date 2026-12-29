package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;
import io.redspace.ironsspellbooks.api.events.InscribeSpellEvent;
import io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableMenu;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.RawDataModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ValidateModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.utils.RestrictedCompoundTag;

import java.util.HashSet;
import java.util.List;

public final class CodexCapacity extends NoLevelsModifier implements RawDataModifierHook, ValidateModifierHook, ToolStatsModifierHook {
    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.addListener(CodexCapacity::onInscribe);
        MinecraftForge.EVENT_BUS.addListener(CodexCapacity::onSync);
    }

    private static void onInscribe(InscribeSpellEvent event) {
        if (!(event.getEntity().containerMenu instanceof InscriptionTableMenu menu)) return;
        ItemStack book = menu.getSpellBookSlot().getItem();
        if (!(book.getItem() instanceof TinkersCodexItem)) return;
        if (!canEdit(book)) {
            event.setCanceled(true);
            return;
        }
        ISpellContainer spells = ISpellContainer.get(book);
        if (spells == null || spells.getActiveSpellCount() >= capacity(ToolStack.from(book))) event.setCanceled(true);
    }

    private static void onSync(OnDatapackSyncEvent event) {
        var players = event.getPlayer() == null ? event.getPlayerList().getPlayers() : List.of(event.getPlayer());
        for (var player : players) {
            for (ItemStack stack : player.getInventory().items) refresh(stack);
            refresh(player.getOffhandItem());
            refresh(Utils.getPlayerSpellbookStack(player));
            if (player.containerMenu instanceof InscriptionTableMenu menu) refresh(menu.getSpellBookSlot().getItem());
        }
    }

    private static void refresh(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof TinkersCodexItem) || !ToolStack.isInitialized(stack)) return;
        if (!canEdit(stack)) return;
        ToolStack tool = ToolStack.from(stack);
        tool.rebuildStats();
        tool.updateStack(stack);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.RAW_DATA, ModifierHooks.VALIDATE, ModifierHooks.TOOL_STATS);
    }

    @Override
    public void addToolStats(IToolContext tool, ModifierEntry entry, ModifierStatsBuilder builder) {
        if (!(tool.getItem() instanceof TinkersCodexItem)) return;
        var materials = tool.getMaterials().getList();
        for (CodexStats.Part part : CodexStats.Part.values()) {
            if (part.ordinal() >= materials.size()) break;
            var id = materials.get(part.ordinal()).getId();
            var previous = LegacyCodexStats.find(id, part);
            if (previous != null && MaterialRegistry.getInstance().getMaterialStats(id, part.id).isEmpty()
                    && MaterialRegistry.getMaterial(id) != IMaterial.UNKNOWN) {
                previous.apply(builder, 1);
            }
        }
    }

    public static int capacity(IToolStackView tool) {
        return CodexStats.limitSlots(tool.getStats().get(CodexStats.SLOTS).intValue());
    }

    @Override
    public void addRawData(IToolStackView tool, ModifierEntry entry, RestrictedCompoundTag tag) {
        if (tool instanceof ToolStack stack && tool.getItem() instanceof TinkersCodexItem) {
            resize(stack.createStack(), capacity(tool));
        }
    }

    @Override
    public void removeRawData(IToolStackView tool, Modifier modifier, RestrictedCompoundTag tag) {}

    @Override
    public Component validate(IToolStackView tool, ModifierEntry entry) {
        if (tool instanceof ToolStack stack) {
            ItemStack book = stack.createStack();
            if (!canEdit(book)) return Component.translatable("recipe.tinkersnewlife.codex_unavailable");
            ISpellContainer spells = ISpellContainer.get(book);
            if (spells == null || spells.getMaxSpellCount() != capacity(tool)) {
                return Component.translatable("recipe.tinkersnewlife.codex_capacity");
            }
        }
        return null;
    }

    public static boolean canEdit(ItemStack stack) {
        CompoundTag root = stack.getTag();
        if (root == null || !MaterialRegistry.isFullyLoaded()) return false;
        ListTag materials = root.getList(ToolStack.TAG_MATERIALS, Tag.TAG_STRING);
        CodexStats.Part[] parts = CodexStats.Part.values();
        if (materials.size() != parts.length) return false;
        for (int i = 0; i < parts.length; i++) {
            MaterialVariantId material = MaterialVariantId.tryParse(materials.getString(i));
            if (material == null || MaterialRegistry.getMaterial(material.getId()) == IMaterial.UNKNOWN
                    || (MaterialRegistry.getInstance().getMaterialStats(material.getId(), parts[i].id).isEmpty()
                    && LegacyCodexStats.find(material.getId(), parts[i]) == null)) return false;
        }
        String key = root.contains(ISpellContainer.NBT) ? ISpellContainer.NBT : ISpellContainer.LEGACY_NBT;
        if (!root.contains(key)) return true;
        CompoundTag container = root.getCompound(key);
        if (!(container.get("data") instanceof ListTag data)) return false;
        int size = container.getInt("maxSpells");
        if (size < 1 || data.size() > size) return false;
        var indices = new HashSet<Integer>();
        for (Tag tag : data) {
            if (!(tag instanceof CompoundTag spell) || !spell.contains("index", Tag.TAG_ANY_NUMERIC)) return false;
            int index = spell.getInt("index");
            ResourceLocation id = ResourceLocation.tryParse(spell.getString("id"));
            if (index < 0 || index >= size || !indices.add(index) || id == null
                    || !SpellRegistry.REGISTRY.get().containsKey(id)) return false;
        }
        return true;
    }

    static void resize(ItemStack stack, int capacity) {
        CompoundTag root = stack.getTag();
        if (root == null || (!root.contains(ISpellContainer.NBT) && !root.contains(ISpellContainer.LEGACY_NBT))) {
            ISpellContainer.set(stack, ISpellContainer.create(capacity, true, true));
            return;
        }
        String key = root.contains(ISpellContainer.NBT) ? ISpellContainer.NBT : ISpellContainer.LEGACY_NBT;
        CompoundTag original = root.getCompound(key);
        if (original.getInt("maxSpells") == capacity || !canEdit(stack)) return;
        CompoundTag resized = original.copy();
        ListTag spells = resized.getList("data", Tag.TAG_COMPOUND);
        if (spells.size() > capacity) return;
        boolean[] used = new boolean[capacity];
        for (int i = 0; i < spells.size(); i++) {
            int index = spells.getCompound(i).getInt("index");
            if (index < capacity) used[index] = true;
        }
        int next = 0;
        for (int i = 0; i < spells.size(); i++) {
            CompoundTag spell = spells.getCompound(i);
            if (spell.getInt("index") < capacity) continue;
            while (used[next]) next++;
            spell.putInt("index", next++);
        }
        resized.putInt("maxSpells", capacity);
        root.put(key, resized);
    }
}
