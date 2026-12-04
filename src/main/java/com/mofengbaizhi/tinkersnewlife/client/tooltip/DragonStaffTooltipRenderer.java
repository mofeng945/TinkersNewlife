package com.mofengbaizhi.tinkersnewlife.client.tooltip;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffSouls;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ModularStaffRenderer;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import java.util.List;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class DragonStaffTooltipRenderer {
    private static final int TOOLTIP_DEPTH = 400;
    private static final int PREVIEW_HEIGHT = 104;
    private static final int EDGE_MARGIN = 5;
    private static final double TAU = Math.PI * 2;

    private DragonStaffTooltipRenderer() {}

    private static boolean appliesTo(ItemStack stack) {
        return stack.getItem() instanceof DragonStaffItem || stack.getItem() instanceof ModularStaffItem;
    }

    private static int preferredPanelWidth(int screenWidth) {
        return Mth.clamp(screenWidth / 3, 52, 100);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void reservePanelWidth(RenderTooltipEvent.GatherComponents event) {
        if (!appliesTo(event.getItemStack())) return;
        int maxWidth = Math.max(1, event.getScreenWidth() - 2 * EDGE_MARGIN - preferredPanelWidth(event.getScreenWidth()));
        if (event.getMaxWidth() > 0) maxWidth = Math.min(maxWidth, event.getMaxWidth());
        event.setMaxWidth(maxWidth);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void positionWithPanel(RenderTooltipEvent.Pre event) {
        if (!appliesTo(event.getItemStack()) || event.getTooltipPositioner() != DefaultTooltipPositioner.INSTANCE) return;
        Size size = Size.of(event);
        int width = size.width + preferredPanelWidth(event.getScreenWidth());
        int height = Math.max(size.height, PREVIEW_HEIGHT);
        int mouseX = event.getX();
        int wantedX = mouseX + 12;
        if (wantedX + width + EDGE_MARGIN > event.getScreenWidth()) wantedX = mouseX - 12 - width;
        int x = Mth.clamp(wantedX, EDGE_MARGIN, Math.max(EDGE_MARGIN, event.getScreenWidth() - width - EDGE_MARGIN));
        int y = Mth.clamp(event.getY() - 12, EDGE_MARGIN,
                Math.max(EDGE_MARGIN, event.getScreenHeight() - height - EDGE_MARGIN));
        // DefaultTooltipPositioner applies its mouse offset to the coordinates supplied by Pre.
        event.setX(x - 12);
        event.setY(y + 12);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(RenderTooltipEvent.Color event) {
        if (!appliesTo(event.getItemStack())) return;
        Size size = Size.of(event);
        int x = event.getX();
        int y = event.getY();
        int panelWidth = Math.min(preferredPanelWidth(event.getGraphics().guiWidth()),
                event.getGraphics().guiWidth() - x - size.width - EDGE_MARGIN);
        if (size.width == 0 || size.height <= 0) return;

        // Non-default positioners can pin the text near the right edge. Preserve that positioning.
        panelWidth = panelWidth >= 16 ? panelWidth : 0;
        int roomBelow = Math.max(0, event.getGraphics().guiHeight() - y - EDGE_MARGIN);
        int height = panelWidth == 0 ? size.height : Math.max(size.height, Math.min(PREVIEW_HEIGHT, roomBelow));
        event.setBackground(0);
        event.setBorderStart(0);
        event.setBorderEnd(0);

        GuiGraphics graphics = event.getGraphics();
        TooltipRenderUtil.renderTooltipBackground(graphics, x, y, size.width + panelWidth, height, TOOLTIP_DEPTH,
                0xF2151021, 0xF20C101B, 0xC9B8794F, 0xB04A477B);
        long time = Util.getMillis();
        if (event.getItemStack().getItem() instanceof DragonStaffItem
                && ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(event.getItemStack()), Modifiers.DRAGON_STAFF.getId()) >= 5) {
            drawOrbitalBackdrop(graphics, x, y, size.width, height, DragonStaffSouls.previewOrbit(event.getItemStack()));
        }
        if (panelWidth != 0) {
            int divider = x + size.width + 2;
            graphics.fillGradient(divider, y - 2, divider + 1, y + height + 2, TOOLTIP_DEPTH,
                    0x627B5E97, 0x24555986);
            drawStaff(graphics, event.getItemStack(), divider + 2, y, x + size.width + panelWidth + 2, y + height, time);
        }
    }

    private record Size(int width, int height) {
        static Size of(RenderTooltipEvent event) {
            int width = 0;
            int height = event.getComponents().size() == 1 ? -2 : 0;
            for (var component : event.getComponents()) {
                width = Math.max(width, component.getWidth(event.getFont()));
                height += component.getHeight();
            }
            return new Size(width, height);
        }
    }

    private static void drawOrbitalBackdrop(GuiGraphics graphics, int x, int y, int width, int height, List<DragonStaffSouls.OrbitSoul> souls) {
        float radius = Math.min(47, Math.min((width + 2) * .41F, (height + 4) * .41F));
        if (radius < 3) return;
        float centerX = x + width * .52F;
        float centerY = y + height * .5F;
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();

        // Overhead view of the collar and the current orbit.
        arc(vertices, matrix, centerX, centerY, 0, radius * .29F, 0, TAU, 24, 0x42547862, 0x00547862);
        arc(vertices, matrix, centerX, centerY, radius * .18F, radius * .23F, Math.PI / 8, TAU, 8, 0x427B758F, 0x7A9F889F);
        arc(vertices, matrix, centerX, centerY, radius * .61F, radius * .61F + .65F, 0, TAU, 36, 0x255B5390, 0x345B5390);
        arc(vertices, matrix, centerX, centerY, radius * .69F, radius * .69F + .55F, 0, TAU, 36, 0x26535F90, 0x16535F90);

        float orbit = radius * .66F;
        for (var soul : souls) {
            int rgb = soul.color();
            double angle = soul.angle();
            for (int segment = 1; segment <= 10; segment++) {
                float thickness = radius * .049F * (1.15F - .09F * segment);
                int alpha = (int) ((75 - 6 * segment) * soul.intensity());
                arc(vertices, matrix, centerX, centerY, orbit - thickness, orbit + thickness,
                        angle - .10 * segment, .10, 1, alpha << 24 | rgb, alpha / 2 << 24 | rgb);
            }
            float orbX = centerX + orbit * (float) Math.cos(angle);
            float orbY = centerY + orbit * (float) Math.sin(angle);
            float core = Math.max(1F, radius * (.065F + .012F * (float) soul.intensity()));
            arc(vertices, matrix, orbX, orbY, 0, core * 3.2F, 0, TAU, 20, ((int) (133 * soul.intensity()) << 24) | rgb, rgb);
            arc(vertices, matrix, orbX, orbY, 0, core, 0, TAU, 16, ((int) (174 * soul.intensity()) << 24) | 0xDBD9FA, ((int) (147 * soul.intensity()) << 24) | rgb);
        }
    }

    private static void arc(VertexConsumer vertices, Matrix4f matrix, float x, float y, float inner, float outer,
                            double start, double sweep, int steps, int innerColor, int outerColor) {
        double step = sweep / steps;
        for (int i = 0; i < steps; i++) {
            double a = start + i * step;
            double b = a + step;
            float ax = (float) Math.cos(a), ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b), by = (float) Math.sin(b);
            point(vertices, matrix, x + inner * ax, y + inner * ay, innerColor);
            point(vertices, matrix, x + inner * bx, y + inner * by, innerColor);
            point(vertices, matrix, x + outer * bx, y + outer * by, outerColor);
            point(vertices, matrix, x + outer * ax, y + outer * ay, outerColor);
        }
    }

    private static void point(VertexConsumer vertices, Matrix4f matrix, float x, float y, int argb) {
        vertices.vertex(matrix, x, y, TOOLTIP_DEPTH).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    private static void drawStaff(GuiGraphics graphics, ItemStack stack, int left, int top, int right, int bottom, long time) {
        if (right <= left || bottom <= top) return;
        var mc = Minecraft.getInstance();
        var renderer = mc.getItemRenderer();
        var model = renderer.getModel(stack, mc.level, null, 0);
        var pose = graphics.pose();
        float scale = Math.min((right - left) * .76F, (bottom - top) * .39F);
        graphics.enableScissor(left, top, right, bottom);
        pose.pushPose();
        try {
            pose.translate((left + right) * .5, (top + bottom) * .5, TOOLTIP_DEPTH + 36);
            if (stack.getItem() instanceof ModularStaffItem) {
                if (ModularStaffRenderer.renderPreview(stack, pose, graphics.bufferSource(),
                        Math.min((right - left) * 1.38F, (bottom - top) * .85F), time)) {
                    graphics.flush();
                    return;
                }
            }
            pose.mulPoseMatrix(new Matrix4f().scaling(1, -1, 1));
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.ZP.rotationDegrees(-10));
            pose.mulPose(Axis.XP.rotationDegrees(12));
            pose.mulPose(Axis.YP.rotationDegrees(360F * (time % 9500) / 9500));
            // Recenter the tall shaft around the midpoint of its baked geometry.
            pose.translate(0, -.242, 0);
            renderer.render(stack, ItemDisplayContext.NONE, false, pose, graphics.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
            graphics.bufferSource().endBatch();
            pose.translate(-.5, -.5, -.5);
            DragonStaffSouls.renderPreview(stack, pose, graphics.bufferSource());
            graphics.bufferSource().endBatch();
        } finally {
            pose.popPose();
            graphics.disableScissor();
        }
    }
}
