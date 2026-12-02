package com.mofengbaizhi.tinkersnewlife.client.tooltip;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordModels;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

/** Held sword preview, sharing the material/glint/edge/rune item rendering path. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordTooltipRenderer {
    private static final int DEPTH = 400;
    private static final int PREVIEW_HEIGHT = 104;
    private static final int MARGIN = 5;
    private static final float PREVIEW_TILT = 8;
    private static final Map<BakedModel, Bounds> BOUNDS = new IdentityHashMap<>();
    private record Bounds(Vec3 center, double halfWidth, double halfHeight, double halfDepth) {}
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

    private FlyingSwordTooltipRenderer() {}

    public static void clearModels() { BOUNDS.clear(); }

    private static int panelWidth(int screenWidth) { return Mth.clamp(screenWidth / 3, 56, 96); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void reserveWidth(RenderTooltipEvent.GatherComponents event) {
        if (!(event.getItemStack().getItem() instanceof FlyingSwordItem)) return;
        int maximum = Math.max(1, event.getScreenWidth() - 2 * MARGIN - panelWidth(event.getScreenWidth()));
        if (event.getMaxWidth() > 0) maximum = Math.min(maximum, event.getMaxWidth());
        event.setMaxWidth(maximum);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void position(RenderTooltipEvent.Pre event) {
        if (!(event.getItemStack().getItem() instanceof FlyingSwordItem)
                || event.getTooltipPositioner() != DefaultTooltipPositioner.INSTANCE) return;
        Size size = Size.of(event);
        int width = size.width() + panelWidth(event.getScreenWidth());
        int height = Math.max(size.height(), PREVIEW_HEIGHT);
        int x = event.getX() + 12;
        if (x + width + MARGIN > event.getScreenWidth()) x = event.getX() - 12 - width;
        x = Mth.clamp(x, MARGIN, Math.max(MARGIN, event.getScreenWidth() - width - MARGIN));
        int y = Mth.clamp(event.getY() - 12, MARGIN,
                Math.max(MARGIN, event.getScreenHeight() - height - MARGIN));
        event.setX(x - 12);
        event.setY(y + 12);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(RenderTooltipEvent.Color event) {
        if (!(event.getItemStack().getItem() instanceof FlyingSwordItem)) return;
        Size size = Size.of(event);
        var graphics = event.getGraphics();
        int x = event.getX(), y = event.getY();
        int width = Math.min(panelWidth(graphics.guiWidth()), graphics.guiWidth() - x - size.width() - MARGIN);
        if (size.width() == 0 || size.height() <= 0 || width < 16) return;
        int height = Math.max(size.height(), Math.min(PREVIEW_HEIGHT, graphics.guiHeight() - y - MARGIN));
        int backgroundStart = event.getBackgroundStart(), backgroundEnd = event.getBackgroundEnd();
        int borderStart = event.getBorderStart(), borderEnd = event.getBorderEnd();
        event.setBackground(0);
        event.setBorderStart(0);
        event.setBorderEnd(0);
        TooltipRenderUtil.renderTooltipBackground(graphics, x, y, size.width() + width, height, DEPTH,
                backgroundStart, backgroundEnd, borderStart, borderEnd);
        int divider = x + size.width() + 2;
        graphics.fillGradient(divider, y - 2, divider + 1, y + height + 2, DEPTH, 0x62749FAD, 0x24426871);
        drawSword(graphics, event.getItemStack(), divider + 3, Math.max(y, MARGIN),
                x + size.width() + width + 2, Math.min(y + height, graphics.guiHeight() - MARGIN));
    }

    private static void drawSword(GuiGraphics graphics, ItemStack stack, int left, int top, int right, int bottom) {
        if (right - left <= 8 || bottom - top <= 20) return;
        var client = Minecraft.getInstance();
        var model = FlyingSwordModels.heldPreviewModel(stack);
        var bounds = bounds(model);
        double scale = Math.min((right - left - 8) / (2 * bounds.halfWidth()),
                (bottom - top - 20) / (2 * bounds.halfHeight()));
        double time = client.level == null ? Util.getMillis() / 50.0 : client.level.getGameTime() + client.getFrameTime();
        double hover = Math.sin(time * .12) * 6;
        float rotation = 360f * (Util.getMillis() % 18000) / 18000;
        var pose = graphics.pose();
        // Finish the background before changing the light setup and the depth-tested item pass.
        graphics.flush();
        graphics.enableScissor(left, top, right, bottom);
        pose.pushPose();
        Lighting.setupFor3DItems();
        RenderSystem.enableDepthTest();
        try {
            double depth = DEPTH + Math.max(36, bounds.halfDepth() * scale + 8);
            pose.translate((left + right) * .5, (top + bottom) * .5 - hover, depth);
            pose.scale((float) scale, (float) -scale, (float) scale);
            pose.mulPose(Axis.XP.rotationDegrees(PREVIEW_TILT));
            pose.mulPose(Axis.YP.rotationDegrees(rotation));
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            // ItemRenderer adds its own -.5 translation after selecting the NONE transform.
            pose.translate(.5 - bounds.center().x, .5 - bounds.center().y, .5 - bounds.center().z);
            FlyingSwordEdgeFlow.renderPreview(() -> client.getItemRenderer().render(stack, ItemDisplayContext.NONE,
                    false, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model));
            graphics.bufferSource().endBatch();
        } finally {
            pose.popPose();
            graphics.disableScissor();
            Lighting.setupFor3DItems();
        }
    }

    private static Bounds bounds(BakedModel model) {
        var cached = BOUNDS.get(model);
        if (cached != null) return cached;
        if (BOUNDS.size() >= 256) BOUNDS.clear();
        var outline = new ArrayList<Vec3>();
        var faces = new ArrayList<Vec3>();
        var random = RandomSource.create(42);
        for (int side = 0; side <= Direction.values().length; side++) {
            Direction face = side == Direction.values().length ? null : Direction.values()[side];
            random.setSeed(42);
            for (var quad : model.getQuads(null, face, random)) {
                int[] data = quad.getVertices();
                int stride = data.length / 4;
                var points = quad.getDirection().getAxis() == Direction.Axis.Z ? faces : outline;
                for (int corner = 0; corner < 4; corner++) {
                    int offset = corner * stride;
                    double x = Float.intBitsToFloat(data[offset]);
                    double y = Float.intBitsToFloat(data[offset + 1]);
                    double z = Float.intBitsToFloat(data[offset + 2]);
                    // Match the upright 45-degree sword alignment before measuring its silhouette.
                    points.add(new Vec3((x - y) / Math.sqrt(2), (x + y) / Math.sqrt(2), z));
                }
            }
        }
        // Generated sprite side faces follow the opaque outline. Front quads include transparent corners.
        var points = outline.isEmpty() ? faces : outline;
        double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
        double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        for (var point : points) {
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }
        var center = new Vec3(.5, .5, .5);
        double halfWidth = .75, halfHeight = .75, halfDepth = .75;
        if (Double.isFinite(minX)) {
            double centerX = (minX + maxX) / 2, centerY = (minY + maxY) / 2;
            center = new Vec3((centerX + centerY) / Math.sqrt(2), (centerY - centerX) / Math.sqrt(2),
                    (minZ + maxZ) / 2);
            double radius = Math.hypot((maxX - minX) / 2, (maxZ - minZ) / 2);
            double height = (maxY - minY) / 2;
            double tilt = Math.toRadians(PREVIEW_TILT);
            halfWidth = Math.max(.01, radius);
            halfHeight = Math.max(.01, height * Math.cos(tilt) + radius * Math.sin(tilt));
            halfDepth = Math.max(.01, height * Math.sin(tilt) + radius * Math.cos(tilt));
        }
        var result = new Bounds(center, halfWidth, halfHeight, halfDepth);
        BOUNDS.put(model, result);
        return result;
    }
}
