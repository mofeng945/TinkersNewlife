package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

public final class EtherealModifier extends Modifier {
    private static final ModifierId ID = new ModifierId(TinkersNewlife.prefix("ethereal"));

    public static boolean active(ItemStack stack) {
        if (!(stack.getItem() instanceof slimeknights.tconstruct.library.tools.item.IModifiable)) return false;
        var tool = ToolHelper.getToolStack(stack);
        return tool != null && ToolHelper.getActiveModifierLevel(tool, ID) > 0;
    }

    @Override protected void registerHooks(ModuleHookMap.Builder builder) {
        builder.addHook((ToolStatsModifierHook) (tool, entry, stats) -> {
            var parts = slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook.parts(tool.getDefinition());
            int etheriumGrips = 0;
            for (int i = 0; i < Math.min(parts.size(), tool.getMaterials().size()); i++) {
                if (parts.get(i).getStatType().equals(slimeknights.tconstruct.tools.stats.GripMaterialStats.ID)
                        && tool.getMaterial(i).getVariant().toString().equals("tinkersnewlife:etherium")) etheriumGrips++;
            }
            ToolStats.ATTACK_DAMAGE.multiply(stats, (1 + .07 * entry.getLevel()) * (1 + .05 * etheriumGrips));
            ToolStats.DURABILITY.multiply(stats, 1 + .15 * entry.getLevel());
        }, ModifierHooks.TOOL_STATS);
    }

}
