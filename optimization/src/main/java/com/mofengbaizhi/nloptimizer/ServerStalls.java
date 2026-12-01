package com.mofengbaizhi.nloptimizer;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.EventPriority;

/** Samples a stuck dedicated-server tick while the work is still on the stack. */
final class ServerStalls {
    private static final long SLOW_TICK = TimeUnit.MILLISECONDS.toNanos(250);
    private static final long REPORT_INTERVAL = TimeUnit.SECONDS.toNanos(10);
    private volatile long tickStart;
    private volatile int playerCount;
    private Thread sampler;

    static void register(IEventBus bus) {
        var monitor = new ServerStalls();
        bus.addListener(monitor::start);
        bus.addListener(EventPriority.HIGHEST, monitor::beginTick);
        bus.addListener(EventPriority.LOWEST, monitor::endTick);
        bus.addListener(monitor::stop);
    }

    private void start(ServerStartedEvent event) {
        if (!event.getServer().isDedicatedServer() || sampler != null) return;
        Thread serverThread = Thread.currentThread();
        sampler = new Thread(() -> sample(serverThread), "NL Optimizer server stall sampler");
        sampler.setDaemon(true);
        sampler.start();
    }

    private void beginTick(TickEvent.ServerTickEvent event) {
        if (sampler != null && event.phase == TickEvent.Phase.START) {
            playerCount = event.getServer().getPlayerList().getPlayerCount();
            tickStart = System.nanoTime();
        }
    }

    private void endTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tickStart = 0;
    }

    private void stop(ServerStoppingEvent event) {
        tickStart = 0;
        if (sampler != null) {
            sampler.interrupt();
            sampler = null;
        }
    }

    private void sample(Thread serverThread) {
        long lastReport = System.nanoTime() - REPORT_INTERVAL;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
            long start = tickStart;
            long now = System.nanoTime();
            if (start == 0 || now - start < SLOW_TICK || now - lastReport < REPORT_INTERVAL
                    || playerCount < 2 || !NlOptimizer.metricsEnabled()) continue;
            var frames = serverThread.getStackTrace();
            if (start != tickStart || frames.length == 0) continue;
            String stack = Arrays.stream(frames).limit(20).map(StackTraceElement::toString)
                    .collect(Collectors.joining(" <- "));
            NlOptimizer.LOGGER.info("[NL Optimizer] Dedicated server tick still running after {} ms ({} players): {}",
                    TimeUnit.NANOSECONDS.toMillis(now - start), playerCount, stack);
            lastReport = now;
        }
    }
}
