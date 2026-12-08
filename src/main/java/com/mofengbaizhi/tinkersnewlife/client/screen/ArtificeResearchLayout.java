package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mojang.math.Axis;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;

import java.util.List;
import java.util.Map;

/** Coordinates relative to the research window, measured at each node's center. */
public final class ArtificeResearchLayout {
    private static final Map<ResourceLocation, Position> NODES = Map.of(
            TinkersNewlife.prefix("melting_hell"), new Position(98, 58),
            TinkersNewlife.prefix("slime_contraption"), new Position(208, 120),
            TinkersNewlife.prefix("clay_double"), new Position(154, 182),
            TinkersNewlife.prefix("slime_trap"), new Position(98, 182),
            TinkersNewlife.prefix("tinkering_strike"), new Position(44, 120),
            TinkersNewlife.prefix("living_furnace"), new Position(98, 120),
            TinkersNewlife.prefix("portable_tank"), new Position(154, 120),
            TinkersNewlife.prefix("artifice_ward"), new Position(154, 58),
            TinkersNewlife.prefix("magma_cluster"), new Position(44, 58),
            TinkersNewlife.prefix("slime_cannon"), new Position(208, 58));

    private static final List<Link> LINKS = List.of(
            new Link("living_furnace", "portable_tank"),
            new Link("living_furnace", "melting_hell"),
            new Link("living_furnace", "tinkering_strike"),
            new Link("living_furnace", "slime_trap"),
            new Link("portable_tank", "slime_contraption"),
            new Link("portable_tank", "clay_double"),
            new Link("portable_tank", "artifice_ward"),
            new Link("melting_hell", "magma_cluster"),
            new Link("slime_contraption", "slime_cannon"));

    private ArtificeResearchLayout() {}

    public static Position position(ResourceLocation spell) {
        return NODES.get(spell);
    }

    public static Position extension(int index) {
        return new Position(42 + index % 5 * 42, 220 + index / 5 * 45);
    }

    public static void drawLinks(GuiGraphics gui, Map<ResourceLocation, AbstractSpell> spells,
                                 Player player, int left, int top, Vec2 offset, float partialTick) {
        int originX = left + (int) offset.x;
        int originY = top + (int) offset.y;
        int pulse = (int) (30 * (1 + Mth.sin((player.tickCount + partialTick) * 0.1F)));
        gui.enableScissor(left + 9, top + 18, left + 243, top + 247);
        try {
            for (Link link : LINKS) {
                AbstractSpell from = spells.get(link.from());
                AbstractSpell to = spells.get(link.to());
                if (from == null || to == null) continue;
                drawLink(gui, NODES.get(link.from()), NODES.get(link.to()), originX, originY,
                        !from.requiresLearning() || from.isLearned(player),
                        !to.requiresLearning() || to.isLearned(player), pulse);
            }
        } finally {
            gui.disableScissor();
        }
    }

    private static void drawLink(GuiGraphics gui, Position from, Position to, int originX, int originY,
                                 boolean fromUnlocked, boolean toUnlocked, int pulse) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        int length = (int) Math.round(Math.hypot(dx, dy));
        int start = 13;
        int end = length - start;
        int middle = length / 2;
        int warm = 0xFFE7A05C + (pulse << 8);
        int dim = 0xFF94674D;
        gui.pose().pushPose();
        try {
            gui.pose().translate(originX + from.x(), originY + from.y(), 0);
            gui.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            gui.fill(start, -1, end, 2, 0xFF402B27);
            gui.fill(start, 0, middle, 1, fromUnlocked ? warm : dim);
            gui.fill(middle, 0, end, 1, toUnlocked ? warm : dim);
            gui.fill(middle - 1, -1, middle + 2, 2, fromUnlocked && toUnlocked ? 0xFFEBC48D : dim);
            gui.fill(middle, 0, middle + 1, 1, 0xFFFFD398);
        } finally {
            gui.pose().popPose();
        }
    }

    private record Link(ResourceLocation from, ResourceLocation to) {
        private Link(String from, String to) {
            this(TinkersNewlife.prefix(from), TinkersNewlife.prefix(to));
        }
    }

    public record Position(int x, int y) {}
}
