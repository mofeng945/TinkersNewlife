package com.mofengbaizhi.starall_lib.api.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.IntSupplier;

/** Budgeted nearby and global sweeps. Only visits already loaded chunks, once per tick per world. */
public final class LoadedChunkSweep {
    @FunctionalInterface public interface Visitor {
        void visit(ServerLevel level, LevelChunk chunk, long gameTime);
    }

    private final int radius;
    private final int nearBudget;
    private final IntSupplier globalBudget;
    private final Random random;
    private final Visitor visitor;

    public LoadedChunkSweep(int radius, int nearBudget, IntSupplier globalBudget, Random random, Visitor visitor) {
        this.radius = radius;
        this.nearBudget = nearBudget;
        this.globalBudget = globalBudget;
        this.random = random;
        this.visitor = visitor;
    }

    // ---- 全局轮询（覆盖"离玩家很远"的容器/机器）----
    /** 各维度已加载区块（由 ChunkEvent.Load/Unload 维护，避免反射拿 ChunkMap） */
    private final Map<ServerLevel, Set<Long>> loaded =
            new ConcurrentHashMap<>();
    /** 各维度待扫区块（用 ConcurrentLinkedDeque，新加载的区块 addFirst 优先扫） */
    private final Map<ServerLevel, ConcurrentLinkedDeque<Long>> queues =
            new ConcurrentHashMap<>();
    public void loaded(ServerLevel level, long key) {
        loaded.computeIfAbsent(level,
                k -> ConcurrentHashMap.newKeySet()).add(key);
        queues.computeIfAbsent(level,
                k -> new ConcurrentLinkedDeque<>()).addFirst(key);
    }

    /** 区块卸载：移出登记（别让队列无限增长） */
    public void unloaded(ServerLevel level, long key) {
        Set<Long> set = loaded.get(level);
        if (set != null) set.remove(key);
    }
    public void clear() {
        loaded.clear();
        queues.clear();
        clearNearSweep();
    }

    public boolean nearQueueEmpty() { return nearQueue.isEmpty(); }

    private void tickGlobalSweep(MinecraftServer server, Set<SweepChunkKey> visited) {
        int budget = globalBudget.getAsInt();
        if (budget <= 0 || server == null) return;
        int scanned = 0;
        while (scanned < budget) {
            boolean any = false;
            for (ServerLevel level : server.getAllLevels()) {
                if (scanned >= budget) break;
                Long key = nextGlobalChunk(level);
                if (key == null) continue;
                any = true;
                scanned++;
                sweepChunkOnce(level, key, visited);
            }
            if (!any) break;
        }
    }

    /** 取该维度下一个待扫区块；队列空了就从"已加载集合"重新装满一轮 */
    private Long nextGlobalChunk(ServerLevel level) {
        var queue = queues.computeIfAbsent(level,
                k -> new ConcurrentLinkedDeque<>());
        Long key = queue.pollFirst();
        if (key != null) return key;
        Set<Long> set = loaded.get(level);
        if (set == null || set.isEmpty()) return null;
        for (Long k : set) queue.addLast(k);
        return queue.pollFirst();
    }
    /** 待扫区块队列（围绕某个玩家，轮流换人） */
    private final ArrayDeque<ChunkPos> nearQueue =
            new ArrayDeque<>();
    private UUID sweepPlayerId;
    private ServerLevel sweepLevel;

    private record SweepChunkKey(ServerLevel level, long chunkPos) {}

    public void tick(MinecraftServer server) {
        // The near-player pass and the global fallback share this tick's deduplication only.
        Set<SweepChunkKey> visited = new HashSet<>();
        tickContainerSweep(server, visited);
        tickGlobalSweep(server, visited);
    }

    private void sweepChunkOnce(ServerLevel level, long key, Set<SweepChunkKey> visited) {
        if (!visited.add(new SweepChunkKey(level, key))) return;
        LevelChunk chunk = level.getChunkSource()
                .getChunkNow(ChunkPos.getX(key),
                        ChunkPos.getZ(key));
        if (chunk != null) visitor.visit(level, chunk, level.getGameTime());
    }
    private void tickContainerSweep(MinecraftServer server, Set<SweepChunkKey> visited) {
        if (server == null) return;
        for (int n = 0; n < nearBudget; n++) {
            if (nearQueue.isEmpty() && !buildSweepQueue(server)) return;
            ChunkPos cp = nearQueue.poll();
            ServerPlayer owner = sweepPlayerId == null ? null
                    : server.getPlayerList().getPlayer(sweepPlayerId);
            if (owner == null || owner.serverLevel() != sweepLevel) {
                clearNearSweep();
                return;
            }
            sweepChunkOnce(sweepLevel, cp.toLong(), visited);
        }
    }

    private void clearNearSweep() {
        nearQueue.clear();
        sweepPlayerId = null;
        sweepLevel = null;
    }

    public void unload(ServerLevel level) {
        loaded.remove(level);
        queues.remove(level);
        if (sweepLevel == level) clearNearSweep();
    }

    private boolean buildSweepQueue(MinecraftServer server) {
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return false;
        ServerPlayer sp = players.get(random.nextInt(players.size()));
        sweepPlayerId = sp.getUUID();
        ServerLevel level = sp.serverLevel();
        sweepLevel = level;
        ChunkPos center = new ChunkPos(sp.blockPosition());
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int x = center.x + dx, z = center.z + dz;
                if (level.getChunkSource().getChunkNow(x, z) != null) {
                    nearQueue.add(new ChunkPos(x, z));
                }
            }
        }
        return !nearQueue.isEmpty();
    }
}
