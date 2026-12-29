package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public final class CodexDisplay {
    private static final ResourceLocation SPREAD = TinkersNewlife.prefix("textures/gui/tnl_codex/spread.png");
    private static final ResourceLocation COVER = TinkersNewlife.prefix("textures/gui/tnl_codex/cover.png");
    private static final int INK = 0xff482e38;
    private static final int VIOLET = 0xff612c6a;
    private static final int[] DISTANCE = {0, 24, 43, 58};
    private static final int[] SIZE = {32, 24, 20, 16};
    private static long openedAt;
    private static long turnedAt;
    private static int direction;

    private CodexDisplay() {}

    public static void open() {
        openedAt = Util.getMillis();
        direction = 0;
    }

    public static boolean turn(double delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || !SpellWheelOverlay.instance.active || delta == 0) {
            return false;
        }
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        if (count > 1) {
            direction = delta < 0 ? 1 : -1;
            manager.makeSelection(Math.floorMod(manager.getSelectionIndex() + direction, count));
            turnedAt = Util.getMillis();
        }
        return true;
    }

    public static void renderCards(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()
                || SpellWheelOverlay.instance.active || minecraft.screen != null) return;
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        if (count == 0) return;
        int selected = Mth.clamp(manager.getSelectionIndex(), 0, count - 1);
        int center = width - 25;
        for (int depth = 3; depth > 0; depth--) {
            if (selected >= depth) card(graphics, manager.getSpellData(selected - depth), center, height / 2 - DISTANCE[depth], depth);
            if (selected + depth < count) card(graphics, manager.getSpellData(selected + depth), center, height / 2 + DISTANCE[depth], depth);
        }
        card(graphics, manager.getSpellData(selected), center, height / 2, 0);
    }

    private static void card(GuiGraphics graphics, SpellData spell, int centerX, int centerY, int depth) {
        int size = SIZE[depth];
        int left = centerX - size / 2;
        int top = centerY - size / 2;
        graphics.fill(left - 1, top - 1, left + size + 1, top + size + 1, 0xd0191028);
        graphics.fill(left, top, left + size, top + size, depth == 0 ? 0xffffd475 : 0xff917496);
        graphics.fill(left + 1, top + 1, left + size - 1, top + size - 1, 0xff271836);
        icon(graphics, spell, left + 3, top + 3, size - 6);
    }

    private static void icon(GuiGraphics graphics, SpellData data, int left, int top, int size) {
        graphics.blit(data.getSpell().getSpellIconResource(), left, top, size, size, 0, 0, 16, 16, 16, 16);
    }

    public static boolean renderBook(GuiGraphics graphics, int width, int height) {
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        if (count == 0) return false;
        int selected = Mth.clamp(manager.getSelectionIndex(), 0, count - 1);
        long now = Util.getMillis();
        float progress = Mth.clamp((now - openedAt) / 260f, 0, 1);
        float opening = 1 - (1 - progress) * (1 - progress);
        float scale = Math.min(1.65f, Math.min(width / 350f, height / 248f)) * (0.8f + 0.2f * opening);
        graphics.fill(0, 0, width, height, 0x850e091b);
        graphics.pose().pushPose();
        graphics.pose().translate(width / 2f, height / 2f + (1 - opening) * height / 3f, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.pose().translate(-160, -112, 0);
        int leftWidth = (int)(160 * opening);
        graphics.blit(SPREAD, 160, 0, 160, 224, 160, 0, 160, 224, 320, 224);
        if (leftWidth > 0) graphics.blit(SPREAD, 160 - leftWidth, 0, leftWidth, 224, 0, 0, 160, 224, 320, 224);
        if (progress < 1) {
            graphics.blit(COVER, 160, 4, 160 - leftWidth, 212, 0, 0, 30, 47, 30, 47);
        } else {
            drawEntry(graphics, manager.getSpellData(selected), selected, count);
            float turn = (now - turnedAt) / 205f;
            if (direction != 0 && turn < 1) {
                int edge = Math.round(146 * direction * Mth.cos(turn * Mth.PI));
                int rise = Math.round(8 * Mth.sin(turn * Mth.PI));
                graphics.blit(SPREAD, 160 + Math.min(0, edge), 7 - rise, Math.abs(edge), 197 + rise,
                        edge < 0 ? 9 : 164, 8, 146, 195, 320, 224);
            }
        }
        graphics.pose().popPose();
        return true;
    }

    private static void drawEntry(GuiGraphics graphics, SpellData data, int selected, int count) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        Font font = minecraft.font;
        AbstractSpell spell = data.getSpell();
        int level = spell.getLevelFor(data.getLevel(), player);
        graphics.fill(61, 31, 99, 69, 0xffaf7d44);
        graphics.fill(62, 32, 98, 68, 0xff352044);
        icon(graphics, data, 64, 34, 32);
        centered(graphics, font, spell.getDisplayName(player).getString(), 80, 77, VIOLET);
        centered(graphics, font, spell.getSchoolType().getDisplayName().getString(), 80, 92, INK);
        graphics.fill(34, 106, 126, 107, 0xffb68c57);
        centered(graphics, font, I18n.get("ui.irons_spellbooks.level", level), 80, 115, INK);
        centered(graphics, font, I18n.get("ui.irons_spellbooks.mana_cost", spell.getManaCost(level)), 80, 131, INK);
        centered(graphics, font, I18n.get("gui.tinkersnewlife.codex.cast",
                Utils.timeFromTicks(spell.getEffectiveCastTime(level, player), 1)), 80, 147, INK);
        centered(graphics, font, I18n.get("ui.irons_spellbooks.cooldown",
                Utils.timeFromTicks(Utils.applyCooldownReduction(spell.getSpellCooldown(), player), 1)), 80, 163, INK);
        centered(graphics, font, I18n.get("gui.tinkersnewlife.codex.lore"), 240, 36, VIOLET);
        ResourceLocation id = spell.getSpellResource();
        String guide = "spell." + id.getNamespace() + "." + id.getPath() + ".guide";
        String lore = I18n.exists(guide) ? I18n.get(guide) : String.join(" ",
                spell.getUniqueInfo(level, player).stream().map(Component::getString).toList());
        if (lore.isBlank()) lore = I18n.get("gui.tinkersnewlife.codex.unknown");
        float scale = 1;
        List<FormattedCharSequence> lines = font.split(Component.literal(lore), 116);
        while (lines.size() * 12 * scale > 110 && scale > 0.25f) {
            scale *= 0.9f;
            lines = font.split(Component.literal(lore), (int)(116 / scale));
        }
        graphics.pose().pushPose();
        graphics.pose().translate(182, 56, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int line = 0; line < lines.size() && line * 12 * scale < 110; line++) {
            graphics.drawString(font, lines.get(line), 0, line * 12, INK, false);
        }
        graphics.pose().popPose();
        centered(graphics, font, (selected + 1) + " / " + count, 240, 171, VIOLET);
    }

    private static void centered(GuiGraphics graphics, Font font, String text, int center, int top, int color) {
        int width = font.width(text);
        float scale = Math.min(1, 118f / Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(center, top, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, -width / 2, 0, color, false);
        graphics.pose().popPose();
    }
}
