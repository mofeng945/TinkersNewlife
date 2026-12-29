package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.google.gson.JsonParser;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;
import slimeknights.tconstruct.library.materials.definition.MaterialId;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class LegacyCodexStats {
    private static final Map<String, Map<CodexStats.Part, CodexStats.Values>> PREVIOUS = load();

    private LegacyCodexStats() {}

    static CodexStats.Values find(MaterialId material, CodexStats.Part part) {
        var parts = PREVIOUS.get(material.toString());
        return parts == null ? null : parts.get(part);
    }

    private static Map<String, Map<CodexStats.Part, CodexStats.Values>> load() {
        var result = new HashMap<String, Map<CodexStats.Part, CodexStats.Values>>();
        var stream = LegacyCodexStats.class.getResourceAsStream("/tinkersnewlife_codex_legacy.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(material -> {
                var parts = new EnumMap<CodexStats.Part, CodexStats.Values>(CodexStats.Part.class);
                for (var part : CodexStats.Part.values()) {
                    var values = material.getValue().getAsJsonObject().getAsJsonArray(part.id.getPath());
                    if (values != null) {
                        parts.put(part, new CodexStats.Values(part, values.get(0).getAsFloat(), values.get(1).getAsFloat()));
                    }
                }
                result.put(material.getKey(), parts);
            });
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return result;
    }
}
