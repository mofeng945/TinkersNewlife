package com.mofengbaizhi.nloptimizer;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import java.util.concurrent.TimeUnit;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class LoadingWindow {
    private static long lastPoll;
    private static boolean polling;
    private static boolean redrawFailed;
    private static Class<?> lastReportedScreen;
    private static final com.mojang.blaze3d.vertex.BufferBuilder LOADING_BUFFER =
            new com.mojang.blaze3d.vertex.BufferBuilder(4096);

    private LoadingWindow() {}

    public static void poll() {
        if (!NlOptimizer.keepLoadingWindowResponsive() || !RenderSystem.isOnRenderThread() || polling) return;
        long now = System.nanoTime();
        if (now - lastPoll < TimeUnit.MILLISECONDS.toNanos(100)) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || !(client.screen instanceof GenericDirtMessageScreen
                || client.screen instanceof ReceivingLevelScreen)) return;
        lastPoll = now;
        polling = true;
        try {
            GLFW.glfwPollEvents();
            if (!redrawFailed && NlOptimizer.redrawLoadingScreen() && client.getOverlay() == null
                    && (client.screen instanceof GenericDirtMessageScreen || client.screen instanceof ReceivingLevelScreen)
                    && GLFW.glfwGetWindowAttrib(client.getWindow().getWindow(), GLFW.GLFW_ICONIFIED) == GLFW.GLFW_FALSE) {
                redraw(client);
            }
        } finally {
            polling = false;
        }
    }

    private static void redraw(Minecraft client) {
        var window = client.getWindow();
        var target = client.getMainRenderTarget();
        if (target == null || window.getWidth() <= 0 || window.getHeight() <= 0) return;
        int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        var projection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        try {
            target.bindWrite(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            int width = window.getGuiScaledWidth();
            int height = window.getGuiScaledHeight();
            float farPlane = net.minecraftforge.client.ForgeHooksClient.getGuiFarPlane();
            RenderSystem.setProjectionMatrix(new org.joml.Matrix4f().setOrtho(0, width, height, 0, 1000, farPlane),
                    com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
            modelView.setIdentity();
            modelView.translate(0, 0, 1000 - farPlane);
            RenderSystem.applyModelViewMatrix();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
            var graphics = new net.minecraft.client.gui.GuiGraphics(client,
                    net.minecraft.client.renderer.MultiBufferSource.immediate(LOADING_BUFFER));
            int mouseX = (int) (client.mouseHandler.xpos() * width / window.getScreenWidth());
            int mouseY = (int) (client.mouseHandler.ypos() * height / window.getScreenHeight());
            net.minecraftforge.client.ForgeHooksClient.drawScreen(client.screen, graphics, mouseX, mouseY,
                    client.getDeltaFrameTime());
            graphics.flush();
            target.unbindWrite();
            target.blitToScreen(window.getWidth(), window.getHeight());
            window.updateDisplay();
            if (client.screen != null && client.screen.getClass() != lastReportedScreen) {
                lastReportedScreen = client.screen.getClass();
                NlOptimizer.LOGGER.debug("[NL Optimizer] Loading screen redrawn between tasks: {}", lastReportedScreen.getName());
            }
        } catch (RuntimeException exception) {
            redrawFailed = true;
            NlOptimizer.LOGGER.warn("[NL Optimizer] Loading redraw disabled for this session", exception);
        } finally {
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        }
    }
}
