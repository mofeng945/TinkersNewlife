package com.mofengbaizhi.starall_lib.api.client;

import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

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
        drawCards(graphics, center, centerY, selected, count, 0, icons, index -> 0);
    }

    public static final class CardSlider {
        private int previous;
        private int previousCount;
        private long started;
        private float displacement;
        private int scrollDirection;

        public void scroll(int direction) {
            scrollDirection = Integer.signum(direction);
        }

        private float remaining(long now) {
            float time = Mth.clamp((now - started) / 180f, 0, 1);
            return displacement * (1 - time) * (1 - time);
        }

        public void draw(GuiGraphics graphics, int center, int centerY, int selected, int count,
                         IntFunction<ResourceLocation> icons) {
            draw(graphics, center, centerY, selected, count, icons, index -> 0);
        }

        public void draw(GuiGraphics graphics, int center, int centerY, int selected, int count,
                         IntFunction<ResourceLocation> icons, IntToDoubleFunction cooldowns) {
            long now = Util.getMillis();
            if (count != previousCount || count <= 1) {
                displacement = 0;
            } else if (selected != previous) {
                int delta = Math.floorMod(selected - previous, count);
                if (delta * 2 > count || (delta * 2 == count && scrollDirection < 0)) delta -= count;
                displacement = Mth.clamp(remaining(now) + delta, -3f, 3f);
                started = now;
            }
            previous = selected;
            previousCount = count;
            scrollDirection = 0;
            drawCards(graphics, center, centerY, selected, count, remaining(now), icons, cooldowns);
        }
    }

    private static void drawCards(GuiGraphics graphics, int center, int centerY, int selected, int count,
                                  float shift, IntFunction<ResourceLocation> icons, IntToDoubleFunction cooldowns) {
        if (count <= 0) return;
        int radius = Math.min(3, count - 1);
        int nearest = Math.round(-shift);
        for (int depth = radius + 1; depth > 0; depth--) {
            drawSlot(graphics, center, centerY, selected, count, nearest - depth, shift, radius, icons, cooldowns);
            drawSlot(graphics, center, centerY, selected, count, nearest + depth, shift, radius, icons, cooldowns);
        }
        drawSlot(graphics, center, centerY, selected, count, nearest, shift, radius, icons, cooldowns);
        graphics.blit(WIDGETS, center - 17, centerY - 17, 34, 32, 0, 22, 24, 22, 256, 256);
    }

    private static void drawSlot(GuiGraphics graphics, int centerX, int centerY, int selected, int count,
                                 int offset, float shift, int radius, IntFunction<ResourceLocation> icons,
                                 IntToDoubleFunction cooldowns) {
        float position = offset + shift;
        float distance = Math.abs(position);
        int depth = (int)distance;
        if (depth > radius) return;
        float fraction = distance - depth;
        int nextSize = depth == radius ? 0 : SIZE[depth + 1];
        int nextDistance = depth == radius ? DISTANCE[depth] + SIZE[depth] / 2 : DISTANCE[depth + 1];
        int size = 2 * Math.round(Mth.lerp(fraction, SIZE[depth], nextSize) / 2f);
        if (size < 4) return;
        centerY += Math.round(Math.signum(position) * Mth.lerp(fraction, DISTANCE[depth], nextDistance));
        int index = Math.floorMod(selected + offset, count);
        int left = centerX - size / 2;
        int top = centerY - size / 2;
        int half = size / 2;
        graphics.blit(WIDGETS, left, top, half, size, 0, 0, 11, 22, 256, 256);
        graphics.blit(WIDGETS, centerX, top, half, size, 171, 0, 11, 22, 256, 256);
        int inset = Math.round(size * 3f / 22);
        int iconLeft = left + inset;
        int iconTop = top + inset;
        int iconSize = size - inset * 2;
        icon(graphics, icons.apply(index), iconLeft, iconTop, iconSize);
        double cooldown = Mth.clamp(cooldowns.applyAsDouble(index), 0, 1);
        if (cooldown > 0) {
            int bottom = iconTop + iconSize;
            int height = (int) Math.ceil(cooldown * iconSize);
            graphics.fill(iconLeft, bottom - height, iconLeft + iconSize, bottom, 0x99000000);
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
        lore(graphics, title, lore, "", "", selected, count);
    }

    public static void lore(GuiGraphics graphics, String title, String lore, String effectTitle,
                            String effects, int selected, int count) {
        Font font = Minecraft.getInstance().font;
        centered(graphics, font, title, 240, 36, VIOLET);
        float scale = 1;
        List<FormattedCharSequence> description;
        List<FormattedCharSequence> details;
        int heading = effects.isBlank() ? 0 : 18;
        while (true) {
            int width = (int)(116 / scale);
            description = font.split(Component.literal(lore), width);
            details = heading == 0 ? List.of() : font.split(Component.literal(effects), width);
            if ((description.size() + details.size()) * 12 * scale + heading <= 110 || scale <= 0.25f) break;
            scale = Math.max(0.25f, scale * 0.9f);
        }
        int height = (description.size() + details.size()) * 12 + heading;
        scale = Math.min(scale, 110f / Math.max(1, height));
        graphics.pose().pushPose();
        graphics.pose().translate(182, 56, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int line = 0; line < description.size(); line++) {
            graphics.drawString(font, description.get(line), 0, line * 12, INK, false);
        }
        if (!details.isEmpty()) {
            centered(graphics, font, effectTitle, Math.round(58 / scale), description.size() * 12 + 4, VIOLET);
            for (int line = 0; line < details.size(); line++) {
                graphics.drawString(font, details.get(line), 0, (description.size() + line) * 12 + 18, INK, false);
            }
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
