package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffSouls;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
abstract class DragonStaffInventoryGlowMixin {
    @Unique private static final int[] tnl$sweepColors = {0xc16a73, 0x9675cd, 0x6799cc};
    @Unique private static final String tnl$itemArgs = "(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V";

    @Inject(method = {"renderItem" + tnl$itemArgs, "m_280405_" + tnl$itemArgs}, at = @At("HEAD"), remap = false, require = 1)
    private void tnl$drawHexagram(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int depth, CallbackInfo ci) {
        if (!tnl$hasStaffEffects(stack)) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        long time = Util.getMillis();
        double progress = (time % 2600) / 2600.0;
        int sweepColor = tnl$sweepColors[(int) (time / 2600 % tnl$sweepColors.length)];
        float centerX = x + 8, centerY = y + 7.25f;
        double rotation = Math.PI * 2 * (time % 12000) / 12000.0;
        for (int i = 0; i < 32; i++) {
            double a = rotation + Math.PI * 2 * i / 32;
            double b = rotation + Math.PI * 2 * (i + 1) / 32;
            tnl$sealLine(vertices, matrix, centerX, centerY, 7.0f, a, b, .22f, progress, sweepColor);
        }
        for (int tick = 0; tick < 6; tick++) {
            double angle = rotation + tick * Math.PI / 3 - Math.PI / 2;
            tnl$sealLine(vertices, matrix, centerX, centerY, 7.0f, angle - .045, angle + .045,
                    .44f, progress, sweepColor);
        }
        for (int triangle = 0; triangle < 2; triangle++) {
            double start = rotation - Math.PI / 2 + triangle * Math.PI;
            for (int edge = 0; edge < 3; edge++) {
                double a = start + edge * Math.PI * 2 / 3;
                double b = a + Math.PI * 2 / 3;
                tnl$sealLine(vertices, matrix, centerX, centerY, 6.35f, a, b, .32f, progress, sweepColor);
            }
        }
        graphics.flush();
    }

    @Inject(method = {"renderItem" + tnl$itemArgs, "m_280405_" + tnl$itemArgs}, at = @At("RETURN"), remap = false, require = 1)
    private void tnl$drawStoredSouls(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int depth, CallbackInfo ci) {
        if (!(stack.getItem() instanceof DragonStaffItem)) return;
        var souls = DragonStaffSouls.previewOrbit(stack).stream().filter(soul -> soul.intensity() == 1).toList();
        if (souls.isEmpty()) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        float spacing = Math.min(2.6f, 12.5f / Math.max(1, souls.size() - 1));
        for (int i = 0; i < souls.size(); i++) {
            float offset = (i - (souls.size() - 1) * .5f) * spacing;
            float cx = x + 8 + offset;
            float cy = y + 14.45f - offset * offset * .022f;
            int color = souls.get(i).color();
            float z = 151 + Math.max(0, depth);
            tnl$strip(vertices, matrix, cx - .89f, cy, cy, cx, cy - .89f, cy + .89f, z, 0x50141120, 0xEE141120);
            tnl$strip(vertices, matrix, cx, cy - .89f, cy + .89f, cx + .89f, cy, cy, z, 0xEE141120, 0x50141120);
            tnl$strip(vertices, matrix, cx - .51f, cy, cy, cx, cy - .60f, cy + .60f, z + 1, 0xD0000000 | color, 0xFF000000 | color);
            tnl$strip(vertices, matrix, cx, cy - .60f, cy + .60f, cx + .51f, cy, cy, z + 1, 0xFF000000 | color, 0xD0000000 | color);
        }
        graphics.flush();
    }

    @Unique
    private static boolean tnl$hasStaffEffects(ItemStack stack) {
        return stack.getItem() instanceof DragonStaffItem && stack.getTag() != null
                && ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(stack), Modifiers.DRAGON_STAFF.getId()) >= 5;
    }

    @Unique
    private static void tnl$sealLine(VertexConsumer vertices, Matrix4f matrix, float cx, float cy, float radius,
                                     double start, double end, float halfWidth, double progress, int sweepColor) {
        float x0 = (float) Math.cos(start) * radius, y0 = (float) Math.sin(start) * radius;
        float x1 = (float) Math.cos(end) * radius, y1 = (float) Math.sin(end) * radius;
        float dx = x1 - x0, dy = y1 - y0;
        double length = Math.hypot(dx, dy);
        float nx = (float) (-dy * halfWidth / length), ny = (float) (dx * halfWidth / length);
        int segments = (int) Math.ceil(length);
        for (int i = 0; i < segments; i++) {
            float from = (float) i / segments, to = (float) (i + 1) / segments;
            float ax = x0 + dx * from, ay = y0 + dy * from;
            float bx = x0 + dx * to, by = y0 + dy * to;
            int a = tnl$sweep(.5 + ax / 15, progress, sweepColor);
            int b = tnl$sweep(.5 + bx / 15, progress, sweepColor);
            tnl$point(vertices, matrix, cx + ax + nx, cy + ay + ny, 2, a);
            tnl$point(vertices, matrix, cx + bx + nx, cy + by + ny, 2, b);
            tnl$point(vertices, matrix, cx + bx - nx, cy + by - ny, 2, b);
            tnl$point(vertices, matrix, cx + ax - nx, cy + ay - ny, 2, a);
        }
    }

    @Unique
    private static int tnl$sweep(double position, double progress, int color) {
        double light = Math.max(0, 1 - Math.abs(position - (progress * 1.5 - .25)) / .22);
        return light == 0 ? 0x7050526C : ((int) (100 + 109 * light * light) << 24) | color;
    }

    @Unique
    private static void tnl$strip(VertexConsumer vertices, Matrix4f matrix, float x0, float y0, float y1,
                                  float x1, float y2, float y3, float z, int left, int right) {
        tnl$point(vertices, matrix, x1, Math.max(y2, y3), z, right);
        tnl$point(vertices, matrix, x1, Math.min(y2, y3), z, right);
        tnl$point(vertices, matrix, x0, Math.min(y0, y1), z, left);
        tnl$point(vertices, matrix, x0, Math.max(y0, y1), z, left);
    }

    @Unique
    private static void tnl$point(VertexConsumer vertices, Matrix4f matrix, float x, float y, float z, int argb) {
        vertices.vertex(matrix, x, y, z).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }
}
