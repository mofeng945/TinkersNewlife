package com.mofengbaizhi.nloptimizer;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Optional multiplayer load shedding through vanilla's simulation-distance API. */
final class AdaptiveSimulation {
    private int baseline = -1;
    private int applied = -1;
    private int hotSeconds;
    private int coolSeconds;

    static void register(IEventBus bus) {
        var controller = new AdaptiveSimulation();
        bus.addListener(controller::tick);
        bus.addListener(controller::stopping);
    }

    private void tick(TickEvent.ServerTickEvent event) {
        var server = event.getServer();
        // IntegratedServer reapplies the host's option each tick.
        if (event.phase != TickEvent.Phase.END || !server.isDedicatedServer() || server.getTickCount() % 20 != 0) return;
        var players = server.getPlayerList();
        int current = players.getSimulationDistance();
        if (applied != -1 && current != applied) reset();
        int configuredFloor = NlOptimizer.SIMULATION_FLOOR.get();
        if (configuredFloor == 0 || players.getPlayerCount() < 2) {
            restore(server);
            return;
        }
        if (applied == -1) baseline = current;
        int floor = Math.min(baseline, Math.max(2, configuredFloor));
        if (current < floor) {
            apply(server, floor, server.getAverageTickTime());
            return;
        }
        float mspt = server.getAverageTickTime();
        hotSeconds = mspt >= 55 ? hotSeconds + 1 : 0;
        coolSeconds = mspt <= 38 ? coolSeconds + 1 : 0;
        if (hotSeconds >= 10 && current > floor) {
            apply(server, current - 1, mspt);
        } else if (coolSeconds >= 30 && current < baseline && applied != -1) {
            apply(server, current + 1, mspt);
        }
    }

    private void apply(MinecraftServer server, int distance, float mspt) {
        server.getPlayerList().setSimulationDistance(distance);
        applied = distance;
        hotSeconds = coolSeconds = 0;
        NlOptimizer.LOGGER.info("[NL Optimizer] Simulation distance {} (baseline {}, average tick {} ms)", distance, baseline, mspt);
    }

    private void stopping(ServerStoppingEvent event) {
        restore(event.getServer());
    }

    private void restore(MinecraftServer server) {
        if (applied != -1 && server.getPlayerList().getSimulationDistance() == applied && applied != baseline) {
            server.getPlayerList().setSimulationDistance(baseline);
        }
        reset();
    }

    private void reset() {
        baseline = applied = -1;
        hotSeconds = coolSeconds = 0;
    }
}
