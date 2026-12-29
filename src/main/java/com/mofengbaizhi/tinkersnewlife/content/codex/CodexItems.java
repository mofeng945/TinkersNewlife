package com.mofengbaizhi.tinkersnewlife.content.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.CodexCapacity;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.TinkersCodexItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;

import java.util.ArrayList;
import java.util.List;

public final class CodexItems {
    public static final ToolDefinition DEFINITION = ToolDefinition.create(TinkersNewlife.prefix("tinkers_codex"));
    public static final RegistryObject<Item> BOOK = ModItems.IRON_SPELLBOOKS_ITEMS.register("tinkers_codex", TinkersCodexItem::new);
    public static final List<RegistryObject<ToolPartItem>> PARTS = new ArrayList<>();
    public static final List<RegistryObject<Item>> CASTS = new ArrayList<>();

    private CodexItems() {}

    public static void registerParts() {
        Modifiers.MODIFIERS.register("codex_binding", CodexCapacity::new);
        CodexCapacity.registerEvents();
        for (CodexStats.Part part : CodexStats.Part.values()) {
            String name = part.id.getPath();
            PARTS.add(ModItems.IRON_SPELLBOOKS_ITEMS.register(name, () -> new ToolPartItem(new Item.Properties(), part.id)));
            for (String suffix : List.of("_cast", "_sand_cast", "_red_sand_cast")) {
                CASTS.add(ModItems.IRON_SPELLBOOKS_ITEMS.register(name + suffix, () -> new Item(new Item.Properties().stacksTo(1))));
            }
        }
    }
}
