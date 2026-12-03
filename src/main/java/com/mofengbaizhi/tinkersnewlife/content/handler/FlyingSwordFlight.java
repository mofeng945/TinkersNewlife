package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection;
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

/** Server-owned flight session, mounting timeline and observer synchronization. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class FlyingSwordFlight {
    public static final int LAUNCH_TICKS = 18;
    public static final int HOLD_TICKS = 10;
    public static final double GUIDED_SPEED = .60;
    public enum Stage { IDLE, LAUNCHING, RIDING }
    private record Flight(ServerLevel level, Stage stage, long startedAt, boolean creativeFlight) {}
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    private FlyingSwordFlight() {}

    public static boolean canRide(Player player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()
                || player.isFallFlying() || player.isSwimming()) return false;
        var tool = ToolHelper.getToolStack(FlyingSwordCuriosHandler.equippedSwordOf(player));
        return tool != null && !tool.isBroken();
    }

    public static boolean isActive(Player player) {
        return FLIGHTS.containsKey(player.getUUID());
    }

    /** Shared by local movement prediction and server-side movement. */
    public static boolean isGuided(Player player) {
        return player.getAbilities().flying && canRide(player)
                && !FlyingSwordCuriosHandler.usesCreativeFlight(player);
    }

    public static void request(ServerPlayer player, boolean start) {
        if (!start) {
            if (!AstralProjection.active(player) || !canRide(player)) clear(player);
            sendSelf(player);
            return;
        }
        if (!canRide(player) || FLIGHTS.containsKey(player.getUUID())) {
            player.onUpdateAbilities();
            sendSelf(player);
            return;
        }
        set(player, Stage.LAUNCHING);
        FlyingSwordCuriosHandler.updateFlightPermission(player);
        player.getAbilities().flying = true;
        player.fallDistance = 0;
        if (player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, .18, 0));
            player.setOnGround(false);
            player.hurtMarked = true;
        }
        player.onUpdateAbilities();
    }

    private static void sendSelf(ServerPlayer player) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view(player, FLIGHTS.get(player.getUUID())));
    }

    private static FlyingSwordFlightPackets.View view(ServerPlayer player, Flight flight) {
        return new FlyingSwordFlightPackets.View(player.getUUID(), flight == null ? Stage.IDLE : flight.stage,
                flight == null ? player.serverLevel().getGameTime() : flight.startedAt);
    }

    private static void set(ServerPlayer player, Stage stage) {
        var flight = new Flight(player.serverLevel(), stage, player.serverLevel().getGameTime(),
                FlyingSwordCuriosHandler.usesCreativeFlight(player));
        FLIGHTS.put(player.getUUID(), flight);
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), view(player, flight));
    }

    private static void clear(ServerPlayer player) {
        if (FLIGHTS.remove(player.getUUID()) == null) return;
        player.getAbilities().flying = false;
        player.setDeltaMovement(player.getDeltaMovement().scale(.25));
        FlyingSwordCuriosHandler.updateFlightPermission(player);
        player.onUpdateAbilities();
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), view(player, null));
    }

    public static void updateProjectionFlight(ServerPlayer player) {
        if (canRide(player)) {
            Flight flight = FLIGHTS.get(player.getUUID());
            if (flight != null && (flight.level != player.serverLevel()
                    || flight.creativeFlight != FlyingSwordCuriosHandler.usesCreativeFlight(player))) {
                clear(player);
            }
            if (!isActive(player)) request(player, true);
        } else {
            clear(player);
        }
        if (!player.getAbilities().mayfly || !player.getAbilities().flying) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        boolean projecting = AstralProjection.active(player);
        if (projecting) updateProjectionFlight(player);
        Flight flight = FLIGHTS.get(player.getUUID());
        if (!canRide(player)) {
            clear(player);
            return;
        }
        if (flight == null) {
            if (player.getAbilities().flying && FlyingSwordCuriosHandler.usesCreativeFlight(player)) request(player, true);
            return;
        }
        if (flight.level != player.serverLevel() || !player.getAbilities().flying
                || flight.creativeFlight != FlyingSwordCuriosHandler.usesCreativeFlight(player)
                || (!projecting && !flight.creativeFlight && player.isShiftKeyDown())) {
            clear(player);
            return;
        }
        player.fallDistance = 0;
        if (flight.stage == Stage.LAUNCHING
                && player.serverLevel().getGameTime() - flight.startedAt >= LAUNCH_TICKS) {
            set(player, Stage.RIDING);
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
