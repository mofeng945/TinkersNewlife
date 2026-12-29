package com.mofengbaizhi.tinkersnewlife.content.codex;

import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.build.ToolStatsModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolContext;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;

public final class CodexBonus extends Modifier implements ToolStatsModifierHook {
    private final FloatToolStat stat;
    private final float amount;

    private CodexBonus(FloatToolStat stat, float amount) {
        this.stat = stat;
        this.amount = amount;
    }

    public static void register() {
        Modifiers.MODIFIERS.register("codex_appendix", () -> new CodexBonus(CodexStats.SLOTS, 2));
        Modifiers.MODIFIERS.register("codex_focus", () -> new CodexBonus(CodexStats.POWER, 0.08f));
        Modifiers.MODIFIERS.register("codex_recall", () -> new CodexBonus(CodexStats.COOLDOWN, 0.05f));
        Modifiers.MODIFIERS.register("codex_shorthand", () -> new CodexBonus(CodexStats.CAST, 0.05f));
        Modifiers.MODIFIERS.register("codex_archive", () -> new CodexBonus(CodexStats.SLOTS, 1));
        Modifiers.MODIFIERS.register("codex_resonance", () -> new CodexBonus(CodexStats.POWER, 0.025f));
        Modifiers.MODIFIERS.register("codex_rhythm", () -> new CodexBonus(CodexStats.COOLDOWN, 0.015f));
        Modifiers.MODIFIERS.register("codex_fluency", () -> new CodexBonus(CodexStats.CAST, 0.015f));
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hooks) {
        super.registerHooks(hooks);
        hooks.addHook(this, ModifierHooks.TOOL_STATS);
    }

    @Override
    public void addToolStats(IToolContext tool, ModifierEntry entry, ModifierStatsBuilder builder) {
        if (IntegrationLoader.isIronSpells() && tool.getItem() == CodexItems.BOOK.get()) {
            stat.add(builder, amount * entry.getLevel());
        }
    }
}
