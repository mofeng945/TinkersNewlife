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
    private static final ResourceLocation WIDGETS = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/widgets.png");
    private static final int INK = 0xff482e38;
    private static final int VIOLET = 0xff612c6a;
    private static final int[] DISTANCE = {0, 24, 43, 58};
    private static final int[] SIZE = {32, 24, 20, 16};

    private BookLayout() {}

    public static void cards(GuiGraphics graphics, int width, int height, int selected, int count,
                             IntFunction<ResourceLocation> icons) {
        cardsAt(graphics, width - 25, height / 2, selected, count, icons);
    }

    public static void cardsAt(GuiGraphics graphics, int center, int centerY, int selected, int count,
                               IntFunction<ResourceLocation> icons) {
        if (count <= 0) return;
        selected = Math.floorMod(selected, count);
        for (int depth = Math.min(3, count - 1); depth > 0; depth--) {
            int above = Math.floorMod(selected - depth, count);
            int below = (selected + depth) % count;
            card(graphics, icons.apply(above), center, centerY - DISTANCE[depth], depth);
            card(graphics, icons.apply(below), center, centerY + DISTANCE[depth], depth);
        }
        card(graphics, icons.apply(selected), center, centerY, 0);
    }

    private static void card(GuiGraphics graphics, ResourceLocation spell, int centerX, int centerY, int depth) {
        int size = SIZE[depth];
        int left = centerX - size / 2;
        int top = centerY - size / 2;
        int half = size / 2;
        graphics.blit(WIDGETS, left, top, half, size, 0, 0, 11, 22, 256, 256);
        graphics.blit(WIDGETS, centerX, top, half, size, 171, 0, 11, 22, 256, 256);
        int inset = Math.round(size * 3f / 22);
        icon(graphics, spell, left + inset, top + inset, size - inset * 2);
        if (depth == 0) {
            graphics.blit(WIDGETS, left - 1, top - 1, size + 2, size, 0, 22, 24, 22, 256, 256);
        }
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
