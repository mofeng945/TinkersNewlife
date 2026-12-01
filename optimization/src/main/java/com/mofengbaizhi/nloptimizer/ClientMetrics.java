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
    private static final int[] FRAME_TIMES = new int[251];
    private static final long SAMPLE_WINDOW = java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
    private static long lastFrame;
    private static long sampleStart;
    private static long totalFrameTime;
    private static int frames;
    private static long skippedAmbient;

    public static void ambientParticleSkipped() {
        skippedAmbient++;
    }

    @SubscribeEvent
    public static void screen(ScreenEvent.Render.Post event) {
        if (!titleLogged && event.getScreen() instanceof TitleScreen) {
            titleLogged = true;
            StartupLogging.finish();
            if (NlOptimizer.METRICS.get()) {
                NlOptimizer.LOGGER.info("[NL Optimizer] First title screen render at JVM uptime {} ms", NlOptimizer.uptime());
            }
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
        if (inWorld && Minecraft.getInstance().screen == null && loginAt < 0 && NlOptimizer.metricsEnabled()) {
            sampleFrame();
        } else if (lastFrame != 0) {
            resetSamples();
        }
        if (loginAt < 0 || !inWorld) return;
        long now = NlOptimizer.uptime();
        NlOptimizer.LOGGER.info("[NL Optimizer] First render tick after login at JVM uptime {} ms ({} ms after login callback)", now, now - loginAt);
        loginAt = -1;
    }

    private static void sampleFrame() {
        long now = System.nanoTime();
        if (lastFrame == 0) {
            lastFrame = sampleStart = now;
            return;
        }
        long elapsed = now - lastFrame;
        lastFrame = now;
        totalFrameTime += elapsed;
        FRAME_TIMES[(int)Math.min(elapsed / 1_000_000, FRAME_TIMES.length - 1)]++;
        frames++;
        if (now - sampleStart < SAMPLE_WINDOW) return;
        var heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        NlOptimizer.LOGGER.info("[NL Optimizer] Client sample: {} frames, average FPS {}, p95 frame {} ms, p99 frame {} ms, heap {} MiB, skipped ambient particles {}",
                frames, Math.round(frames * 1_000_000_000.0 / totalFrameTime), percentile(95), percentile(99),
                heap.getUsed() >> 20, skippedAmbient);
        resetSamples();
        lastFrame = sampleStart = now;
    }

    private static String percentile(int percent) {
        long rank = (frames * (long) percent + 99) / 100;
        for (int i = 0; i < FRAME_TIMES.length; i++) {
            rank -= FRAME_TIMES[i];
            if (rank <= 0) return i == FRAME_TIMES.length - 1 ? i + "+" : Integer.toString(i);
        }
        return "n/a";
    }

    private static void resetSamples() {
        java.util.Arrays.fill(FRAME_TIMES, 0);
        frames = 0;
        lastFrame = sampleStart = totalFrameTime = skippedAmbient = 0;
    }
}
