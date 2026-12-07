package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Coordinates relative to the research window, measured at each node's center. */
public final class ArtificeResearchLayout {
    private static final Map<ResourceLocation, Position> NODES = Map.of(
            TinkersNewlife.prefix("melting_hell"), new Position(126, 64),
            TinkersNewlife.prefix("slime_contraption"), new Position(182, 105),
            TinkersNewlife.prefix("clay_double"), new Position(162, 174),
            TinkersNewlife.prefix("slime_trap"), new Position(90, 174),
            TinkersNewlife.prefix("tinkering_strike"), new Position(70, 105),
            TinkersNewlife.prefix("living_furnace"), new Position(99, 124),
            TinkersNewlife.prefix("portable_tank"), new Position(153, 124));

    private ArtificeResearchLayout() {}

    public static Position position(ResourceLocation spell) {
        return NODES.get(spell);
    }

    public static Position extension(int index) {
        return new Position(42 + index % 5 * 42, 220 + index / 5 * 45);
    }

    public record Position(int x, int y) {}
}
