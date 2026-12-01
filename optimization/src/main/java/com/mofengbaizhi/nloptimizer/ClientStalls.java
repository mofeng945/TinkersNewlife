package com.mofengbaizhi.nloptimizer;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Samples the render thread during a long gap between frames, including during startup. */
final class ClientStalls {
    private static final long MIN_GAP = TimeUnit.SECONDS.toNanos(2);
    private static final long REPORT_INTERVAL = TimeUnit.SECONDS.toNanos(5);
    private static volatile Thread renderThread;
    private static volatile long lastFrame = System.nanoTime();
    private static volatile String stage = "startup";

    static void register() {
        if (FMLEnvironment.dist == Dist.CLIENT) Client.start();
    }

    static void frame(String currentStage) {
        renderThread = Thread.currentThread();
        stage = currentStage;
        lastFrame = System.nanoTime();
    }

    private static final class Client {
        static void start() {
            Thread sampler = new Thread(Client::sample, "NL Optimizer frame stall sampler");
            sampler.setDaemon(true);
            sampler.start();
        }

        private static void sample() {
            long lastReport = System.nanoTime() - REPORT_INTERVAL;
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
                long now = System.nanoTime();
                long gap = now - lastFrame;
                if (gap < MIN_GAP || now - lastReport < REPORT_INTERVAL || !NlOptimizer.metricsEnabled()) continue;
                Thread target = renderThread;
                if (target == null) {
                    target = Thread.getAllStackTraces().keySet().stream()
                            .filter(thread -> thread.getName().equals("Render thread")).findFirst().orElse(null);
                    if (target != null) renderThread = target;
                }
                if (target == null || !target.isAlive()) continue;
                String stack = Arrays.stream(target.getStackTrace()).limit(14)
                        .map(StackTraceElement::toString).collect(Collectors.joining(" <- "));
                NlOptimizer.LOGGER.info("[NL Optimizer] Frame gap {} ms, stage {}, render thread {}: {}",
                        TimeUnit.NANOSECONDS.toMillis(gap), stage, target.getState(), stack);
                lastReport = now;
            }
        }
    }
}
