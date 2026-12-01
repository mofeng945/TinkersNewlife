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
    private static final ForgeConfigSpec.BooleanValue LOADING_REDRAW;
    private static final ForgeConfigSpec.BooleanValue BUFFER_MAID_VOICE;
    private static final ForgeConfigSpec.BooleanValue PONDER_ZIP_LOOKUP;
    private static final ForgeConfigSpec.IntValue PARTICLE_DISTANCE;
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
        PARTICLE_DISTANCE = builder.comment("Client distance limit for selected vanilla ambient particles. 0 disables it.")
                .defineInRange("ambientParticleDistance", 24, 0, 128);
        LOADING_REDRAW = builder.comment("Redraw supported loading screens at most ten times per second while waiting.")
                .define("redrawLoadingScreen", true);
        BUFFER_MAID_VOICE = builder.comment("Buffer loose Touhou Little Maid Vorbis file reads during resource reload.")
                .define("bufferMaidVoiceFiles", true);
        SPEC = builder.build();
    }

    public static boolean bufferMaidVoiceFiles() {
        return !SPEC.isLoaded() || BUFFER_MAID_VOICE.get();
    }

    public static boolean keepLoadingWindowResponsive() {
        return SPEC.isLoaded() && LOADING_EVENTS.get();
    }

    public static boolean redrawLoadingScreen() {
        return SPEC.isLoaded() && LOADING_REDRAW.get();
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
    private final int[] tickHistogram = new int[251];
    private int tickSamples;

    public NlOptimizer() {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) StartupLogging.install();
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

    public static int ambientParticleDistance() {
        return SPEC.isLoaded() ? PARTICLE_DISTANCE.get() : 0;
    }

    public static boolean skipTooltipIndex() {
        return SPEC.isLoaded() && TOOLTIP_INDEX.get();
    }

    private void onServerStarted(ServerStartedEvent event) {
        if (METRICS.get()) LOGGER.info("[NL Optimizer] Server ready at JVM uptime {} ms", uptime());
    }

    private void onServerStopped(ServerStoppedEvent event) {
        tickStart = 0;
        resetServerSample();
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
            tickHistogram[(int) Math.min(elapsed, tickHistogram.length - 1)]++;
            tickSamples++;
            tickStart = 0;
            logGc(now, event.getServer().getPlayerList().getPlayerCount());
        }
    }

    private void logGc(long now, int onlinePlayers) {
        if (now < nextSummary) return;
        nextSummary = now + TimeUnit.MINUTES.toNanos(1);
        long count = gcTotal(false), millis = gcTotal(true);
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        LOGGER.info("[NL Optimizer] JVM sample: {} GC collections / {} ms reported collector time, heap {} / {} MiB committed",
                count - gcCount, millis - gcTime, heap.getUsed() >> 20, heap.getCommitted() >> 20);
        gcCount = count;
        gcTime = millis;
        LOGGER.info("[NL Optimizer] Server sample: {} players, {} chunk loads ({} new), {}/{} ticks >= 50 ms, p50 {}, p95 {}, p99 {}, max {} ms",
                onlinePlayers, chunkLoads, newChunks, slowTicks, tickSamples,
                percentile(50), percentile(95), percentile(99), maxTickMs);
        resetServerSample();
    }

    private String percentile(int percent) {
        int rank = (tickSamples * percent + 99) / 100;
        for (int i = 0; i < tickHistogram.length; i++) {
            rank -= tickHistogram[i];
            if (rank <= 0) return i == tickHistogram.length - 1 ? Integer.toString(i) + "+" : Integer.toString(i);
        }
        throw new IllegalStateException("Tick histogram count mismatch");
    }

    private void resetServerSample() {
        chunkLoads = newChunks = slowTicks = maxTickMs = 0;
        tickSamples = 0;
        java.util.Arrays.fill(tickHistogram, 0);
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
