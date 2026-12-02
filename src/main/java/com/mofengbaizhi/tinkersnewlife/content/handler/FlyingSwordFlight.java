package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-owned mounting timeline and transition-only synchronization for equipped flying swords. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class FlyingSwordFlight {
    public static final int LAUNCH_TICKS = 18;
    public enum Stage { IDLE, LAUNCHING, RIDING }
    private record Flight(ServerLevel level, Stage stage, long startedAt) {}
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    private FlyingSwordFlight() {}

    public static boolean canRide(Player player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()
                || player.isFallFlying() || player.isSwimming()) return false;
        var tool = ToolHelper.getToolStack(FlyingSwordCuriosHandler.feetSwordOf(player));
        return tool != null && !tool.isBroken();
    }

    public static void request(ServerPlayer player, boolean start) {
        if (!start) {
            if (FLIGHTS.containsKey(player.getUUID())) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                clear(player);
            }
            TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view(player, FLIGHTS.get(player.getUUID())));
            return;
        }
        if (!canRide(player) || !player.getAbilities().mayfly || FLIGHTS.containsKey(player.getUUID())) {
            player.onUpdateAbilities();
            TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view(player, FLIGHTS.get(player.getUUID())));
            return;
        }
        // The sword must reach the feet before this handler enables actual flight.
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        set(player, Stage.LAUNCHING);
    }

    private static FlyingSwordFlightPackets.View view(ServerPlayer player, Flight flight) {
        return new FlyingSwordFlightPackets.View(player.getUUID(), flight == null ? Stage.IDLE : flight.stage,
                flight == null ? player.serverLevel().getGameTime() : flight.startedAt);
    }

    private static void set(ServerPlayer player, Stage stage) {
        var flight = new Flight(player.serverLevel(), stage, player.serverLevel().getGameTime());
        FLIGHTS.put(player.getUUID(), flight);
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), view(player, flight));
    }

    private static void clear(ServerPlayer player) {
        if (FLIGHTS.remove(player.getUUID()) != null) {
            TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), view(player, null));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Flight flight = FLIGHTS.get(player.getUUID());
        if (!canRide(player) || !player.getAbilities().mayfly) {
            clear(player);
            return;
        }
        if (flight != null && flight.level != player.serverLevel()) {
            clear(player);
            return;
        }
        if (flight == null) {
            if (player.getAbilities().flying) request(player, true);
            return;
        }
        if (flight.stage == Stage.LAUNCHING) {
            if (player.serverLevel().getGameTime() - flight.startedAt < LAUNCH_TICKS) return;
            player.getAbilities().flying = true;
            player.fallDistance = 0;
            // A grounded player needs to leave the floor to avoid vanilla immediately ending flight.
            if (player.onGround()) {
                player.setDeltaMovement(player.getDeltaMovement().add(0, .18, 0));
                player.setOnGround(false);
                player.hurtMarked = true;
            }
            player.onUpdateAbilities();
            set(player, Stage.RIDING);
        } else if (!player.getAbilities().flying) {
            clear(player);
        }
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer player) {
            TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> observer), view(player, FLIGHTS.get(player.getUUID())));
        }
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        FLIGHTS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        FLIGHTS.clear();
    }
}
