package com.mofengbaizhi.nloptimizer;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import java.util.concurrent.TimeUnit;
import org.lwjgl.glfw.GLFW;

public final class LoadingWindow {
    private static long lastPoll;
    private static boolean polling;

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
        } finally {
            polling = false;
        }
    }
}
