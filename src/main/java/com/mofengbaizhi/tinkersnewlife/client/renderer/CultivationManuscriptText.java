package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.regex.Pattern;

/** Shared fixed ink smudges for omitted writing on the held page and guide pages. */
public final class CultivationManuscriptText {
    private static final Pattern GAP = Pattern.compile("\\$\\(damaged:([0-9]{1,3})\\)");
    private static final int DAMAGED_INK = 0x6A827B;
    private static final ResourceLocation INK = TinkersNewlife.prefix("textures/item/ancient_cultivation_illegible_ink.png");

    private CultivationManuscriptText() {}

    public static Component weather(String text) {
        MutableComponent result = Component.empty();
        var matcher = GAP.matcher(text);
        int end = 0;
        while (matcher.find()) {
            result.append(text.substring(end, matcher.start()));
            int count = Integer.parseInt(matcher.group(1));
            result.append(Component.literal("墨".repeat(count)).withStyle(Style.EMPTY.withColor(DAMAGED_INK)));
            end = matcher.end();
        }
        return result.append(text.substring(end));
    }

    public static void draw(Font font, FormattedCharSequence line, float x, float y, int color,
                            PoseStack pose, MultiBufferSource buffers, int light) {
        float[] cursor = {x};
        line.accept((index, style, codePoint) -> {
            boolean damaged = style.getColor() != null && style.getColor().getValue() == DAMAGED_INK;
            FormattedCharSequence glyph = FormattedCharSequence.codepoint(codePoint, style.withColor(color & 0xFFFFFF));
            float advance = font.width(glyph);
            if (damaged) {
                // Atlas tiles contain eroded, Gaussian-blurred strokes, matching the dragon manual's fixed ink.
                int tile = Math.floorMod(index * 7 + (int) y * 11, 16);
                float u0 = tile / 16f;
                float u1 = (tile + 1) / 16f;
                float left = cursor[0] - .5f;
                float right = left + advance + 1;
                var vertices = buffers.getBuffer(RenderType.text(INK));
                var matrix = pose.last().pose();
                int red = (color >> 16) & 255;
                int green = (color >> 8) & 255;
                int blue = color & 255;
                int alpha = color >>> 24;
                vertices.vertex(matrix, left, y - 1, 0).color(red, green, blue, alpha).uv(u0, 0).uv2(light).endVertex();
                vertices.vertex(matrix, left, y + 10, 0).color(red, green, blue, alpha).uv(u0, 1).uv2(light).endVertex();
                vertices.vertex(matrix, right, y + 10, 0).color(red, green, blue, alpha).uv(u1, 1).uv2(light).endVertex();
                vertices.vertex(matrix, right, y - 1, 0).color(red, green, blue, alpha).uv(u1, 0).uv2(light).endVertex();
            } else {
                font.drawInBatch(glyph, cursor[0], y, color, false,
                        pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
            }
            cursor[0] += advance;
            return true;
        });
    }
}
