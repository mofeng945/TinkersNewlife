package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;
import io.redspace.ironsspellbooks.api.events.InscribeSpellEvent;
import io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableMenu;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.RawDataModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.build.ValidateModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.utils.RestrictedCompoundTag;

import java.util.List;

public final class CodexCapacity extends NoLevelsModifier implements RawDataModifierHook, ValidateModifierHook {
    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.addListener(CodexCapacity::onInscribe);
        MinecraftForge.EVENT_BUS.addListener(CodexCapacity::onSync);
    }

    private static void onInscribe(InscribeSpellEvent event) {
        if (!(event.getEntity().containerMenu instanceof InscriptionTableMenu menu)) return;
        ItemStack book = menu.getSpellBookSlot().getItem();
        if (!(book.getItem() instanceof TinkersCodexItem)) return;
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
        ToolStack tool = ToolStack.from(stack);
        tool.rebuildStats();
        tool.updateStack(stack);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.RAW_DATA, ModifierHooks.VALIDATE);
    }

    public static int capacity(IToolStackView tool) {
        return Math.max(3, tool.getStats().get(CodexStats.SLOTS).intValue());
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
            ISpellContainer spells = ISpellContainer.get(stack.createStack());
            if (spells == null || spells.getMaxSpellCount() != capacity(tool)) {
                return Component.translatable("recipe.tinkersnewlife.codex_capacity");
            }
        }
        return null;
    }

    static void resize(ItemStack stack, int capacity) {
        ISpellContainer original = ISpellContainer.get(stack);
        if (original == null) {
            if (!ISpellContainer.isSpellContainer(stack)) ISpellContainer.set(stack, ISpellContainer.create(capacity, true, true));
            return;
        }
        if (original.getMaxSpellCount() == capacity) return;
        List<SpellSlot> occupied = original.getActiveSpells();
        int target = Math.max(capacity, occupied.size());
        if (target == original.getMaxSpellCount()) return;
        ISpellContainerMutable result = ISpellContainer.create(target, original.isSpellWheel(), original.mustEquip()).mutableCopy();
        result.setImproved(original.isImproved());
        for (SpellSlot slot : occupied) {
            if (slot.index() < target && !copy(result, slot.spellData(), slot.index())) return;
        }
        for (SpellSlot slot : occupied) {
            if (slot.index() >= target && !copy(result, slot.spellData(), result.getNextAvailableIndex())) return;
        }
        if (result.getActiveSpellCount() == occupied.size()) ISpellContainer.set(stack, result.toImmutable());
    }

    private static boolean copy(ISpellContainerMutable result, SpellData data, int index) {
        return result.addSpellAtIndex(data.getSpell(), data.getLevel(), index, data.isLocked());
    }
}
