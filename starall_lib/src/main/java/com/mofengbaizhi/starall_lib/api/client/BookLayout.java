package com.mofengbaizhi.starall_lib.api.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.IntFunction;

public final class BookLayout {
    private static final int INK = 0xff482e38;
    private static final int VIOLET = 0xff612c6a;
    private static final int[] DISTANCE = {0, 24, 43, 58};
    private static final int[] SIZE = {32, 24, 20, 16};

    private BookLayout() {}

    public static void cards(GuiGraphics graphics, int width, int height, int selected, int count,
                             IntFunction<ResourceLocation> icons) {
        int center = width - 25;
        for (int depth = 3; depth > 0; depth--) {
            if (selected >= depth) card(graphics, icons.apply(selected - depth), center, height / 2 - DISTANCE[depth], depth);
            if (selected + depth < count) card(graphics, icons.apply(selected + depth), center, height / 2 + DISTANCE[depth], depth);
        }
        card(graphics, icons.apply(selected), center, height / 2, 0);
    }

    private static void card(GuiGraphics graphics, ResourceLocation spell, int centerX, int centerY, int depth) {
        int size = SIZE[depth];
        int left = centerX - size / 2;
        int top = centerY - size / 2;
        graphics.fill(left - 1, top - 1, left + size + 1, top + size + 1, 0xd0191028);
        graphics.fill(left, top, left + size, top + size, depth == 0 ? 0xffffd475 : 0xff917496);
        graphics.fill(left + 1, top + 1, left + size - 1, top + size - 1, 0xff271836);
        icon(graphics, spell, left + 3, top + 3, size - 6);
    }

    private static void icon(GuiGraphics graphics, ResourceLocation data, int left, int top, int size) {
        graphics.blit(data, left, top, size, size, 0, 0, 16, 16, 16, 16);
    }

    public static void stats(GuiGraphics graphics, ResourceLocation icon, String title, String school,
                             String level, String mana, String cast, String cooldown) {
        Font font = Minecraft.getInstance().font;
        graphics.pose().pushPose();
        try {
            graphics.fill(61, 31, 99, 69, 0xffaf7d44);
            graphics.pose().translate(0, 0, 0.25f);
            graphics.fill(62, 32, 98, 68, 0xff352044);
            graphics.pose().translate(0, 0, 0.25f);
            icon(graphics, icon, 64, 34, 32);
        } finally {
            graphics.pose().popPose();
        }
        centered(graphics, font, title, 80, 77, VIOLET);
        centered(graphics, font, school, 80, 92, INK);
        graphics.fill(34, 106, 126, 107, 0xffb68c57);
        centered(graphics, font, level, 80, 115, INK);
        centered(graphics, font, mana, 80, 131, INK);
        centered(graphics, font, cast, 80, 147, INK);
        centered(graphics, font, cooldown, 80, 163, INK);
    }

    public static void lore(GuiGraphics graphics, String title, String lore, int selected, int count) {
        Font font = Minecraft.getInstance().font;
        centered(graphics, font, title, 240, 36, VIOLET);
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
