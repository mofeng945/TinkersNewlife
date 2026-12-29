package com.mofengbaizhi.tinkersnewlife.content.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.config.ModConfig;
import net.minecraft.network.chat.Component;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.stats.IMaterialStats;
import slimeknights.tconstruct.library.materials.stats.MaterialStatType;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.stat.FloatToolStat;
import slimeknights.tconstruct.library.tools.stat.IToolStat;
import slimeknights.tconstruct.library.tools.stat.ModifierStatsBuilder;
import slimeknights.tconstruct.library.tools.stat.ToolStatId;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.util.List;

public final class CodexStats {
    public static final int MIN_SLOTS = 9;
    public static final int MAX_SLOTS = 50;

    private CodexStats() {}

    public static int limitSlots(int slots) {
        return Math.max(MIN_SLOTS, Math.min(slots, Math.min(MAX_SLOTS, ModConfig.CODEX_MAX_SLOTS.get())));
    }

    public static final FloatToolStat POWER = percent("spell_power", 0xc279ff);
    public static final FloatToolStat COOLDOWN = percent("cooldown_reduction", 0x62d9ff);
    public static final FloatToolStat CAST = percent("cast_time_reduction", 0xffd66b);
    public static final FloatToolStat SLOTS = ToolStats.register(new FloatToolStat(
            new ToolStatId(TinkersNewlife.MOD_ID, "spell_slots"), 0x87e8b0, 0, 0, MAX_SLOTS) {
        @Override
        public Float build(ModifierStatsBuilder builder, Object values) {
            int bonus = (int)Math.floor(super.build(builder, values) + 0.00001f);
            return (float)limitSlots(3 + bonus);
        }
    });

    private static FloatToolStat percent(String name, int color) {
        return ToolStats.register(new FloatToolStat(new ToolStatId(TinkersNewlife.MOD_ID, name), color, 0, -1, 10) {
            @Override
            public Component formatValue(float value) {
                return IToolStat.formatNumberPercent(getTranslationKey(), getColor(), value);
            }
        });
    }

    public enum Part {
        COVER("book_cover", POWER, "slot_multiplier", null),
        PAGES("book_pages", SLOTS, "cast_time_reduction", CAST),
        SPINE("book_spine", COOLDOWN, "power_multiplier", null),
        INSCRIPTION("inscription", CAST, "spell_power", POWER);

        public final MaterialStatsId id;
        private final FloatToolStat primary;
        private final String secondaryKey;
        private final FloatToolStat secondary;
        private final MaterialStatType<Values> type;

        Part(String name, FloatToolStat primary, String secondaryKey, FloatToolStat secondary) {
            this.id = new MaterialStatsId(TinkersNewlife.MOD_ID, name);
            this.primary = primary;
            this.secondaryKey = secondaryKey;
            this.secondary = secondary;
            FloatLoadable signedPercent = FloatLoadable.range(-1, 10);
            FloatLoadable firstValue = primary == SLOTS ? FloatLoadable.FROM_ZERO : signedPercent;
            FloatLoadable secondValue = secondary == null ? FloatLoadable.FROM_ZERO : signedPercent;
            RecordLoadable<Values> loader = RecordLoadable.create(
                    firstValue.requiredField(primary.getName().getPath(), Values::first),
                    secondValue.requiredField(secondaryKey, Values::second),
                    (first, second) -> new Values(this, first, second));
            type = new MaterialStatType<>(id, new Values(this, 0, secondary == null ? 1 : 0), loader);
        }
    }

    public static boolean isBookPart(MaterialStatsId id) {
        return Part.COVER.id.equals(id) || Part.PAGES.id.equals(id)
                || Part.SPINE.id.equals(id) || Part.INSCRIPTION.id.equals(id);
    }

    public static void register() {
        for (Part part : Part.values()) MaterialRegistry.getInstance().registerStatType(part.type);
    }

    public record Values(Part part, float first, float second) implements IMaterialStats {
        @Override public MaterialStatType<?> getType() { return part.type; }

        @Override
        public void apply(ModifierStatsBuilder builder, float scale) {
            part.primary.add(builder, first * scale);
            if (part.secondary != null) part.secondary.add(builder, second * scale);
            else (part == Part.COVER ? SLOTS : POWER).multiply(builder, 1 + (second - 1) * scale);
        }

        @Override
        public List<Component> getLocalizedInfo() {
            Component extra = part.secondary == null
                    ? Component.translatable("tool_stat.tinkersnewlife." + part.secondaryKey).append(" ×" + second)
                    : part.secondary.formatValue(second);
            return List.of(part.primary.formatValue(first), extra);
        }

        @Override
        public List<Component> getLocalizedDescriptions() {
            return List.of(part.primary.getDescription(),
                    Component.translatable("tool_stat.tinkersnewlife." + part.secondaryKey + ".description"));
        }
    }
}
