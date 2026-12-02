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
    private void tnl$drawDragonEye(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int depth, CallbackInfo ci) {
        if (!tnl$hasStaffEffects(stack)) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        long time = Util.getMillis();
        double progress = (time % 2600) / 2600.0;
        int sweepColor = tnl$sweepColors[(int) (time / 2600 % tnl$sweepColors.length)];
        float centerX = x + 8, centerY = y + 6.3f;
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 16; i++) {
                double a = i / 16.0, b = (i + 1) / 16.0;
                float ax = centerX + (float) ((a - .5) * 15), bx = centerX + (float) ((b - .5) * 15);
                float ay = centerY + side * (float) (3.8 * Math.sin(Math.PI * a));
                float by = centerY + side * (float) (3.8 * Math.sin(Math.PI * b));
                tnl$strip(vertices, matrix, ax, centerY, ay, bx, centerY, by, 1, 0xB01C1829, 0xB01C1829);
                int start = tnl$sweep(a, progress, sweepColor), end = tnl$sweep(b, progress, sweepColor);
                tnl$strip(vertices, matrix, ax, ay - .39f, ay + .39f, bx, by - .39f, by + .39f, 2, start, end);
            }
        }
        tnl$strip(vertices, matrix, centerX - 1, centerY - 1.45f, centerY + 1.45f,
                centerX, centerY - 3, centerY + 3, 2, 0x98595B77, 0xAB8786A0);
        tnl$strip(vertices, matrix, centerX, centerY - 3, centerY + 3,
                centerX + 1, centerY - 1.45f, centerY + 1.45f, 2, 0xAB8786A0, 0x98595B77);
        graphics.flush();
    }

    @Inject(method = {"renderItem" + tnl$itemArgs, "m_280405_" + tnl$itemArgs}, at = @At("RETURN"), remap = false, require = 1)
    private void tnl$drawStoredSouls(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int depth, CallbackInfo ci) {
        if (!tnl$hasStaffEffects(stack)) return;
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
