package com.mofengbaizhi.nloptimizer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NlOptimizer.ID, value = Dist.CLIENT)
public final class ClientMetrics {
    private static boolean titleLogged;
    private static long loginAt = -1;

    @SubscribeEvent
    public static void screen(ScreenEvent.Render.Post event) {
        if (!titleLogged && event.getScreen() instanceof TitleScreen && NlOptimizer.METRICS.get()) {
            titleLogged = true;
            NlOptimizer.LOGGER.info("[NL Optimizer] First title screen render at JVM uptime {} ms", NlOptimizer.uptime());
        }
    }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        if (NlOptimizer.metricsEnabled()) {
            loginAt = NlOptimizer.uptime();
            ClientStalls.frame("joining");
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        loginAt = -1;
    }

    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        boolean inWorld = Minecraft.getInstance().level != null;
        ClientStalls.frame(loginAt >= 0 ? "joining" : inWorld ? "in world" : "menu / opening save");
        if (loginAt < 0 || !inWorld) return;
        long now = NlOptimizer.uptime();
        NlOptimizer.LOGGER.info("[NL Optimizer] First render tick after login at JVM uptime {} ms ({} ms after login callback)", now, now - loginAt);
        loginAt = -1;
    }
}
