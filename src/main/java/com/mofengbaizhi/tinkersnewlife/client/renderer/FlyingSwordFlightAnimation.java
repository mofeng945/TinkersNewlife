package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight.Stage;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Shared back/orbit/mount path and player pose driven by the server's flight state. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordFlightAnimation {
    public record Frame(Vec3 offset, float pitch, float bank, float stance) {}
    private record Flight(Stage stage, long startedAt) {}
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private static ClientLevel world;

    private FlyingSwordFlightAnimation() {}

    private static void checkWorld() {
        var level = Minecraft.getInstance().level;
        if (world != level) {
            FLIGHTS.clear();
            world = level;
        }
    }

    public static void update(UUID playerId, Stage stage, long startedAt) {
        checkWorld();
        if (world == null) return;
        if (stage == Stage.IDLE) FLIGHTS.remove(playerId);
        else FLIGHTS.put(playerId, new Flight(stage, startedAt));
        var player = Minecraft.getInstance().player;
        if (stage == Stage.RIDING && player != null && player.getUUID().equals(playerId) && player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, .18, 0));
            player.setOnGround(false);
        }
    }

    /** Intercepts vanilla's double-jump toggle while an equipped sword supplies the mount sequence. */
    public static boolean changeFlight(LocalPlayer player) {
        checkWorld();
        if (!player.getAbilities().flying) {
            if (FLIGHTS.containsKey(player.getUUID())) {
                update(player.getUUID(), Stage.IDLE, 0);
                TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(false));
            }
            return false;
        }
        if (!FlyingSwordFlight.canRide(player)) return false;
        var flight = FLIGHTS.get(player.getUUID());
        boolean start = flight == null;
        // During mounting a second double-jump cancels the pending request.
        if (flight != null && flight.stage == Stage.RIDING) return false;
        player.getAbilities().flying = false;
        update(player.getUUID(), start ? Stage.LAUNCHING : Stage.IDLE, world.getGameTime());
        TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(start));
        return true;
    }

    public static Frame frame(Player player, float partial) {
        checkWorld();
        double time = player.level().getGameTime() + partial;
        var flight = FLIGHTS.get(player.getUUID());
        if (flight == null || !FlyingSwordFlight.canRide(player)) return idle(time);
        double elapsed = time - flight.startedAt;
        if (flight.stage == Stage.RIDING) return new Frame(new Vec3(0, -.10, 0), 90, 0, 1);
        return launch((float) (elapsed / FlyingSwordFlight.LAUNCH_TICKS));
    }

    public static Frame idle(double time) {
        return new Frame(new Vec3(0, .98 + Math.sin(time * .12) * .025, -.62), 0, 0, 0);
    }

    public static Frame launch(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        if (t < .72f) {
            float orbit = smooth(t / .72f);
            double angle = orbit * Math.PI * 2;
            double radius = .62 + .38 * Math.pow(Math.sin(orbit * Math.PI), 2);
            return new Frame(new Vec3(Math.sin(angle) * radius, .98 + .10 * Math.sin(angle),
                    -Math.cos(angle) * radius), (float) Math.sin(orbit * Math.PI) * 70,
                    (float) Math.sin(angle) * 24, 0);
        }
        if (t < .90f) {
            float dive = smooth((t - .72f) / .18f);
            return new Frame(new Vec3(0, Mth.lerp(dive, .98, -.10), Mth.lerp(dive, -.62, -.85)),
                    90 * dive, 0, 0);
        }
        float insert = smooth((t - .90f) / .10f);
        return new Frame(new Vec3(0, -.10, Mth.lerp(insert, -.85, 0)), 90, 0, insert);
    }

    public static float stance(Player player, float partial) {
        if (FlyingSwordCuriosHandler.feetSwordOf(player).isEmpty()) return 0;
        return frame(player, partial).stance;
    }

    public static boolean armBehind(Player player, HumanoidModel<?> model, HumanoidArm arm) {
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (!player.getItemInHand(hand).isEmpty() || DragonManualThinking.isActive(player)) return false;
        if (model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded()) return false;
        return !player.swinging || player.swingingArm != hand;
    }

    public static void pose(Player player, HumanoidModel<?> model, float partial) {
        float weight = stance(player, partial);
        if (weight <= 0) return;
        // Player model -Z is forward. Both soles stay flat on the blade.
        model.leftLeg.z = Mth.lerp(weight, model.leftLeg.z, -3.1f);
        model.rightLeg.z = Mth.lerp(weight, model.rightLeg.z, 3.1f);
        model.leftLeg.xRot = Mth.lerp(weight, model.leftLeg.xRot, 0);
        model.rightLeg.xRot = Mth.lerp(weight, model.rightLeg.xRot, 0);
        model.leftLeg.yRot = Mth.lerp(weight, model.leftLeg.yRot, -.12f);
        model.rightLeg.yRot = Mth.lerp(weight, model.rightLeg.yRot, .12f);
        model.leftLeg.zRot = Mth.lerp(weight, model.leftLeg.zRot, 0);
        model.rightLeg.zRot = Mth.lerp(weight, model.rightLeg.zRot, 0);
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!armBehind(player, model, arm)) continue;
            var part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            part.xRot = Mth.lerp(weight, part.xRot, .50f);
            part.yRot = Mth.lerp(weight, part.yRot, -side * .24f);
            part.zRot = Mth.lerp(weight, part.zRot, -side * .28f);
        }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null || !event.getItemStack().isEmpty() || player.isUsingItem()
                || DragonManualThinking.isActive(player) || player.swinging) return;
        if (stance(player, event.getPartialTick()) > .8f) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        checkWorld();
        if (world == null) return;
        FLIGHTS.keySet().removeIf(id -> {
            var player = world.getPlayerByUUID(id);
            return player != null && !player.isAlive();
        });
    }

    @SubscribeEvent
    public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel() == world && event.getEntity() instanceof Player player) {
            FLIGHTS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() == world) {
            FLIGHTS.clear();
            world = null;
        }
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
