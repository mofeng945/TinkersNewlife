package com.mofengbaizhi.nloptimizer;

import com.mojang.logging.LogUtils;
import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(NlOptimizer.ID)
public final class NlOptimizer {
    public static final String ID = "nloptimizer";
    static final Logger LOGGER = LogUtils.getLogger();
    private static final ForgeConfigSpec.BooleanValue TOOLTIP_INDEX;
    static final ForgeConfigSpec.BooleanValue METRICS;
    static final ForgeConfigSpec.IntValue SIMULATION_FLOOR;
    private static final ForgeConfigSpec.BooleanValue LOADING_EVENTS;
    private static final ForgeConfigSpec.BooleanValue PONDER_ZIP_LOOKUP;
    private static final ForgeConfigSpec SPEC;
    static {
        var builder = new ForgeConfigSpec.Builder();
        TOOLTIP_INDEX = builder.comment("Skip JEI tooltip search tokens. Disables $ and tooltip-text matches while leaving item-name and recipe lookup available.")
                .define("skipJeiTooltipIndex", true);
        METRICS = builder.comment("Log startup, world join, slow server ticks and one-minute JVM GC summaries.")
                .define("metrics", true);
        SIMULATION_FLOOR = builder.comment("Optional multiplayer simulation distance floor in chunks. 0 disables adaptation. Lower distances can pause distant farms and mobs.")
                .defineInRange("multiplayerSimulationFloor", 0, 0, 32);
        LOADING_EVENTS = builder.comment("Pump window events during supported loading loops.").define("keepLoadingWindowResponsive", true);
        PONDER_ZIP_LOOKUP = builder.comment("Use the ZIP directory to skip archives without Ponderer metadata.").define("fastPonderZipLookup", true);
        SPEC = builder.build();
    }

    public static boolean keepLoadingWindowResponsive() {
        return SPEC.isLoaded() && LOADING_EVENTS.get();
    }

    public static boolean fastPonderZipLookup() {
        return !SPEC.isLoaded() || PONDER_ZIP_LOOKUP.get();
    }

    private long tickStart;
    private long nextSummary = System.nanoTime() + TimeUnit.MINUTES.toNanos(1);
    private long gcCount = gcTotal(false);
    private long gcTime = gcTotal(true);
    private long chunkLoads;
    private long newChunks;
    private long slowTicks;
    private long maxTickMs;

    public NlOptimizer() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC);
        var forge = MinecraftForge.EVENT_BUS;
        ChunkWarmup.register(forge);
        AdaptiveSimulation.register(forge);
        ServerStalls.register(forge);
        ClientStalls.register();
        forge.addListener(this::onServerStarted);
        forge.addListener(this::onServerStopped);
        forge.addListener(this::onServerTick);
        forge.addListener(this::onChunkLoad);
    }

    static boolean metricsEnabled() {
        return !SPEC.isLoaded() || METRICS.get();
    }

    public static boolean skipTooltipIndex() {
        return SPEC.isLoaded() && TOOLTIP_INDEX.get();
    }

    private void onServerStarted(ServerStartedEvent event) {
        if (METRICS.get()) LOGGER.info("[NL Optimizer] Server ready at JVM uptime {} ms", uptime());
    }

    private void onServerStopped(ServerStoppedEvent event) {
        tickStart = chunkLoads = newChunks = slowTicks = maxTickMs = 0;
    }

    private void onChunkLoad(ChunkEvent.Load event) {
        if (!event.getLevel().isClientSide() && METRICS.get()) {
            chunkLoads++;
            if (event.isNewChunk()) newChunks++;
        }
    }

    private void onServerTick(TickEvent.ServerTickEvent event) {
        if (!METRICS.get()) return;
        long now = System.nanoTime();
        if (event.phase == TickEvent.Phase.START) {
            tickStart = now;
        } else if (tickStart != 0) {
            long elapsed = TimeUnit.NANOSECONDS.toMillis(now - tickStart);
            maxTickMs = Math.max(maxTickMs, elapsed);
            if (elapsed >= 50) slowTicks++;
            logGc(now, true);
        }
    }

    synchronized void logGc(long now, boolean server) {
        if (now < nextSummary) return;
        nextSummary = now + TimeUnit.MINUTES.toNanos(1);
        long count = gcTotal(false), millis = gcTotal(true);
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        LOGGER.info("[NL Optimizer] JVM sample: {} GC collections / {} ms reported collector time, heap {} / {} MiB committed",
                count - gcCount, millis - gcTime, heap.getUsed() >> 20, heap.getCommitted() >> 20);
        gcCount = count;
        gcTime = millis;
        if (server) {
            LOGGER.info("[NL Optimizer] Server sample: {} chunk loads ({} new), {} ticks >= 50 ms, max tick {} ms",
                    chunkLoads, newChunks, slowTicks, maxTickMs);
            chunkLoads = newChunks = slowTicks = maxTickMs = 0;
        }
    }

    static long uptime() {
        return ManagementFactory.getRuntimeMXBean().getUptime();
    }

    private static long gcTotal(boolean time) {
        long total = 0;
        for (var collector : ManagementFactory.getGarbageCollectorMXBeans()) {
            total += Math.max(0, time ? collector.getCollectionTime() : collector.getCollectionCount());
        }
        return total;
    }
}
