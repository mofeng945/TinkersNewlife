package com.mofengbaizhi.nloptimizer;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.slf4j.Logger;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Operator-driven, rate-limited pregeneration for commonly travelled areas. */
public final class ChunkWarmup {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_RADIUS = 32;
    private static final int TICKS_PER_REQUEST = 5;
    private static final int TIMEOUT_TICKS = 200;
    private static final int TICKET_TTL = 400;
    // Radius zero gives FULL (level 33), without block or entity ticking.
    private static final int TICKET_RADIUS = 0;
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("nloptimizer_warmup", Comparator.comparingLong(ChunkPos::toLong), TICKET_TTL);

    private final Map<MinecraftServer, Queue> queues = new ConcurrentHashMap<>();

    private ChunkWarmup() {
    }

    /** Call once with the main Forge event bus, on either distribution. */
    public static void register(IEventBus forge) {
        ChunkWarmup warmup = new ChunkWarmup();
        forge.addListener(warmup::registerCommands);
        forge.addListener(warmup::tick);
        forge.addListener(warmup::levelUnload);
        forge.addListener(warmup::serverStopping);
        forge.addListener(warmup::serverStopped);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("nlopt")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("pregen")
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, MAX_RADIUS))
                                .executes(context -> start(context.getSource(), IntegerArgumentType.getInteger(context, "radius"))))
                        .then(Commands.literal("status").executes(context -> status(context.getSource())))
                        .then(Commands.literal("stop").executes(context -> stop(context.getSource()))))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("stop").executes(context -> stop(context.getSource()))));
    }

    private int start(CommandSourceStack source, int radius) {
        MinecraftServer server = source.getServer();
        if (!server.isRunning()) {
            source.sendFailure(Component.literal("The server is stopping."));
            return 0;
        }
        Queue queue = queues.computeIfAbsent(server, ignored -> new Queue());
        if (queue.job != null || queue.pending != null) {
            source.sendFailure(Component.literal("Pregeneration is already active or waiting for an in-flight request to finish."));
            return 0;
        }
        BlockPos origin = BlockPos.containing(source.getPosition());
        if (!Level.isInSpawnableBounds(origin)) {
            source.sendFailure(Component.literal("The pregeneration center must be within world bounds."));
            return 0;
        }
        ServerLevel level = source.getLevel();
        ChunkPos center = new ChunkPos(origin);
        if (!level.getWorldBorder().isWithinBounds(center)) {
            source.sendFailure(Component.literal("The pregeneration center must be inside the world border."));
            return 0;
        }
        Job job = new Job(level, center, radius);
        queue.job = job;
        source.sendSuccess(() -> Component.literal("Pregeneration started for " + job.total + " chunk positions around "
                + center + " in " + level.dimension().location() + " (radius " + radius + " chunks)."), false);
        return 1;
    }

    private int status(CommandSourceStack source) {
        Queue queue = queues.get(source.getServer());
        String message;
        if (queue == null) {
            message = "Pregeneration is idle.";
        } else if (queue.job != null) {
            message = "Pregeneration in " + queue.job.level.dimension().location() + " around " + queue.job.center
                    + ": " + queue.job.progress()
                    + (queue.pending != null ? " In flight: " + queue.pending.pos + "." : "");
        } else {
            message = (queue.pending == null ? "Pregeneration is idle." : "Waiting for the in-flight request to finish.")
                    + (queue.lastResult == null ? "" : " " + queue.lastResult);
        }
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private int stop(CommandSourceStack source) {
        Queue queue = queues.get(source.getServer());
        if (queue == null || queue.job == null) {
            source.sendFailure(Component.literal(queue != null && queue.pending != null
                    ? "Pregeneration has stopped. The in-flight request is still finishing."
                    : "There is no active pregeneration job."));
            return 0;
        }
        queue.stop("Stopped by operator");
        String message = queue.lastResult + (queue.pending == null ? "" : " The in-flight request may still finish.");
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        Queue queue = queues.get(server);
        if (queue == null || !server.isRunning()) {
            return;
        }
        if (queue.cooldown > 0) {
            queue.cooldown--;
        }
        if (queue.pending != null) {
            Pending request = queue.pending;
            if (!request.result.isDone()) {
                if (queue.job != null && server.getTickCount() - request.startTick >= TIMEOUT_TICKS) {
                    queue.stop("Timed out at " + request.pos);
                }
                return;
            }
            request.releaseTicket();
            queue.pending = null;
            if (queue.job != null) {
                try {
                    if (request.result.getNow(false)) {
                        queue.job.ready++;
                    } else {
                        queue.job.failed++;
                    }
                } catch (RuntimeException exception) {
                    queue.job.failed++;
                    LOGGER.warn("Pregeneration request failed at {} in {}", request.pos,
                            queue.job.level.dimension().location(), exception);
                }
            }
        }
        Job job = queue.job;
        if (job == null) {
            return;
        }
        if (job.nextIndex == job.total) {
            queue.finish("Finished");
            return;
        }
        if (queue.cooldown > 0 || !event.haveTime()) {
            return;
        }
        queue.cooldown = TICKS_PER_REQUEST;
        ChunkPos pos = positionAt(job.center, job.nextIndex++);
        if (!withinWorldBounds(pos) || !job.level.getWorldBorder().isWithinBounds(pos)) {
            job.skipped++;
            return;
        }
        Pending request = new Pending(job.level.getChunkSource(), pos, server.getTickCount());
        try {
            request.submit();
            queue.pending = request;
        } catch (RuntimeException exception) {
            request.releaseTicket();
            job.failed++;
            LOGGER.warn("Could not submit pregeneration at {} in {}", pos, job.level.dimension().location(), exception);
            queue.finish("Could not submit a chunk request");
        }
    }

    private void levelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Queue queue = queues.get(level.getServer());
            if (queue != null && queue.job != null && queue.job.level == level) {
                queue.stop("Dimension unloaded");
            }
        }
    }

    private void serverStopping(ServerStoppingEvent event) {
        Queue queue = queues.remove(event.getServer());
        if (queue != null) {
            queue.stop("Server stopping");
        }
    }

    private void serverStopped(ServerStoppedEvent event) {
        // Also clear world references when shutdown skipped ServerStoppingEvent after a crash.
        queues.remove(event.getServer());
    }

    private static boolean withinWorldBounds(ChunkPos pos) {
        return pos.getMinBlockX() >= -Level.MAX_LEVEL_SIZE && pos.getMaxBlockX() < Level.MAX_LEVEL_SIZE
                && pos.getMinBlockZ() >= -Level.MAX_LEVEL_SIZE && pos.getMaxBlockZ() < Level.MAX_LEVEL_SIZE;
    }

    private static ChunkPos positionAt(ChunkPos center, int index) {
        if (index == 0) {
            return center;
        }
        // Each square ring starts at its top-left corner and visits each edge exactly once.
        int ring = ((int) Math.sqrt(index) + 1) / 2;
        int edge = 2 * ring;
        int offset = index - (edge - 1) * (edge - 1);
        int along = offset % edge;
        return switch (offset / edge) {
            case 0 -> new ChunkPos(center.x - ring + along, center.z - ring);
            case 1 -> new ChunkPos(center.x + ring, center.z - ring + along);
            case 2 -> new ChunkPos(center.x + ring - along, center.z + ring);
            default -> new ChunkPos(center.x - ring, center.z + ring - along);
        };
    }

    private static final class Queue {
        private Job job;
        private Pending pending;
        private int cooldown;
        private String lastResult;

        private void stop(String reason) {
            if (pending != null) {
                pending.abandoned = true;
                pending.releaseTicket();
                // Keep the request accounted for until it actually finishes. Cancelling
                // the wrapper future would not stop worldgen already scheduled by vanilla.
            }
            if (job != null) {
                finish(reason);
            }
        }

        private void finish(String reason) {
            lastResult = reason + ". " + job.progress();
            LOGGER.info("Pregeneration in {} around {}. {}", job.level.dimension().location(), job.center, lastResult);
            job = null;
        }
    }

    private static final class Job {
        private final ServerLevel level;
        private final ChunkPos center;
        private final int total;
        private int nextIndex;
        private int ready;
        private int skipped;
        private int failed;

        private Job(ServerLevel level, ChunkPos center, int radius) {
            this.level = level;
            this.center = center;
            int diameter = 2 * radius + 1;
            this.total = diameter * diameter;
        }

        private String progress() {
            return (ready + skipped + failed) + "/" + total + " checked (" + ready + " ready, " + skipped
                    + " outside bounds, " + failed + " failed).";
        }
    }

    private static final class Pending {
        private final ServerChunkCache cache;
        private final ChunkPos pos;
        private final int startTick;
        private boolean ticketHeld;
        private volatile boolean abandoned;
        private CompletableFuture<Boolean> result;

        private Pending(ServerChunkCache cache, ChunkPos pos, int startTick) {
            this.cache = cache;
            this.pos = pos;
            this.startTick = startTick;
        }

        private void submit() {
            ticketHeld = true;
            cache.addRegionTicket(TICKET, pos, TICKET_RADIUS, pos);
            // The public API waits if called on the server thread. Off-thread it queues onto
            // the chunk executor, whose pollTask applies ticket updates before running the request.
            // create=false lets our temporary ticket control when the chunk can unload.
            result = CompletableFuture.supplyAsync(() -> abandoned
                    ? CompletableFuture.completedFuture(false)
                    : cache.getChunkFuture(pos.x, pos.z, ChunkStatus.FULL, false).thenApply(chunk -> chunk.left().isPresent()),
                    Util.backgroundExecutor()).thenCompose(Function.identity());
        }

        private void releaseTicket() {
            if (ticketHeld) {
                ticketHeld = false;
                cache.removeRegionTicket(TICKET, pos, TICKET_RADIUS, pos);
            }
        }
    }
}
