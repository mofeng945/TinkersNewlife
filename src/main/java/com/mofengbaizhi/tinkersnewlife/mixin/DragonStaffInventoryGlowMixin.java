package com.mofengbaizhi.tinkersnewlife.mixin;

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
    @Unique private static final int[] tnl$palette = {0xff404d, 0xb45cff, 0x408fff};
    @Unique private static final String tnl$itemArgs = "(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V";

    @Inject(method = {"renderItem" + tnl$itemArgs, "m_280405_" + tnl$itemArgs}, at = @At("HEAD"), remap = false, require = 1)
    private void tnl$drawStaffHalo(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed, int depth, CallbackInfo ci) {
        if (!(stack.getItem() instanceof DragonStaffItem) || stack.getTag() == null) return;
        var tool = ToolHelper.getToolStack(stack);
        if (tool == null || ToolHelper.getActiveModifierLevel(tool, Modifiers.DRAGON_STAFF.getId()) < 5) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        var matrix = graphics.pose().last().pose();
        var vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        double phase = (Util.getMillis() % 5400) / 1800.0;
        int index = (int) phase;
        float blend = (float) (phase - index);
        blend = blend * blend * (3 - 2 * blend);
        int a = tnl$palette[index], b = tnl$palette[(index + 1) % tnl$palette.length];
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            color |= Math.round(from + (to - from) * blend) << shift;
        }
        for (int i = 0; i < 24; i++) {
            double start = Math.PI * i / 12, end = Math.PI * (i + 1) / 12;
            for (int ring = 0; ring < 4; ring++) {
                tnl$haloVertex(vertices, matrix, x, y, start, ring, color);
                tnl$haloVertex(vertices, matrix, x, y, end, ring, color);
                tnl$haloVertex(vertices, matrix, x, y, end, ring + 1, color);
                tnl$haloVertex(vertices, matrix, x, y, start, ring + 1, color);
            }
        }
        graphics.flush();
    }

    @Unique
    private static void tnl$haloVertex(VertexConsumer vertices, Matrix4f matrix, int x, int y, double angle, int ring, int color) {
        float radius = ring * 2.65f;
        float fade = 1 - ring / 4f;
        int alpha = Math.round(204 * fade * (.65f + .35f * fade));
        vertices.vertex(matrix, x + 8 + (float) Math.cos(angle) * radius, y + 8 + (float) Math.sin(angle) * radius, 1)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }
}
