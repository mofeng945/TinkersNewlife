package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation;
import com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight.Stage;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Uses the configured jump and sneak bindings for guided flight. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFlightInput {
    private static int heldTicks;
    private static Boolean previousMayfly;

    private FlyingSwordFlightInput() {}

    public static boolean mayFlyBeforeSword(Player player) {
        if (player == Minecraft.getInstance().player) {
            return previousMayfly != null ? previousMayfly : player.getAbilities().mayfly;
        }
        return !FlyingSwordFlightAnimation.hasFlightSession(player) && player.getAbilities().mayfly;
    }

    public static void reset() {
        heldTicks = 0;
        previousMayfly = null;
    }

    public static void stopped(LocalPlayer player) {
        if (AstralProjection.active(player)) {
            reset();
            return;
        }
        if (previousMayfly == null) return;
        player.getAbilities().flying = false;
        player.getAbilities().mayfly = previousMayfly || FlyingSwordCuriosHandler.usesCreativeFlight(player);
        player.setDeltaMovement(player.getDeltaMovement().scale(.25));
        previousMayfly = null;
    }

    @SubscribeEvent
    public static void input(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        var minecraft = Minecraft.getInstance();
        if (!FlyingSwordFlight.canRide(player)
                || FlyingSwordCuriosHandler.usesCreativeFlight(player)) {
            heldTicks = 0;
            return;
        }
        if (FlyingSwordFlightAnimation.isFlying(player)) {
            heldTicks = 0;
            if (event.getInput().shiftKeyDown) {
                FlyingSwordFlightAnimation.update(player.getUUID(), Stage.IDLE, 0);
                TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(false));
                player.onUpdateAbilities();
            } else {
                // Prevent vanilla double-jump toggles and jump-key ascent during guided flight.
                event.getInput().jumping = false;
            }
            return;
        }
        if (minecraft.screen != null || !minecraft.options.keyJump.isDown() || minecraft.options.keyShift.isDown()) {
            heldTicks = 0;
            return;
        }
        if (++heldTicks < FlyingSwordFlight.HOLD_TICKS) return;
        heldTicks = 0;
        previousMayfly = player.getAbilities().mayfly;
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.fallDistance = 0;
        FlyingSwordFlightAnimation.update(player.getUUID(), Stage.LAUNCHING, player.level().getGameTime());
        TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(true));
        player.onUpdateAbilities();
        event.getInput().jumping = false;
    }
}
