package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordFlightInput;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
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
            FlyingSwordFlightInput.reset();
            world = level;
        }
    }

    public static void update(UUID playerId, Stage stage, long startedAt) {
        checkWorld();
        if (world == null) return;
        var previous = FLIGHTS.get(playerId);
        if (stage == Stage.IDLE) FLIGHTS.remove(playerId);
        else FLIGHTS.put(playerId, new Flight(stage, startedAt));
        var player = Minecraft.getInstance().player;
        if (stage == Stage.IDLE && player != null && player.getUUID().equals(playerId)) {
            FlyingSwordFlightInput.stopped(player);
        }
        if (stage == Stage.LAUNCHING && previous == null && player != null
                && player.getUUID().equals(playerId) && player.onGround()) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, .18, 0));
            player.setOnGround(false);
        }
    }

    /** Keeps vanilla's immediate flight toggle and starts the synchronized visual sequence. */
    public static void changeFlight(LocalPlayer player) {
        checkWorld();
        if (world == null) return;
        if (!player.getAbilities().flying) {
            if (FLIGHTS.containsKey(player.getUUID())) {
                update(player.getUUID(), Stage.IDLE, 0);
                TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(false));
            }
        } else if (FlyingSwordFlight.canRide(player) && !FLIGHTS.containsKey(player.getUUID())) {
            if (!FlyingSwordCuriosHandler.usesCreativeFlight(player)) {
                player.getAbilities().flying = false;
                return;
            }
            update(player.getUUID(), Stage.LAUNCHING, world.getGameTime());
            TinkersNewlife.CHANNEL.sendToServer(new FlyingSwordFlightPackets.Request(true));
        }
    }

    public static Frame frame(Player player, float partial) {
        checkWorld();
        double time = player.level().getGameTime() + partial;
        var flight = FLIGHTS.get(player.getUUID());
        if (flight == null || !FlyingSwordFlight.canRide(player)) return idle(time);
        double elapsed = time - flight.startedAt;
        if (flight.stage == Stage.RIDING) return riding(player, partial);
        float progress = (float) (elapsed / FlyingSwordFlight.LAUNCH_TICKS);
        var frame = launch(progress);
        double hover = Math.sin(flight.startedAt * .12) * .10 * (1 - smooth(progress / .72f));
        int level = FlyingSwordFormation.level(FlyingSwordCuriosHandler.equippedSwordOf(player));
        int base = FlyingSwordFormation.baseIndex(level);
        var origin = FlyingSwordFormation.offset(base, level + 1, 0);
        float fanWeight = 1 - smooth(progress / .20f);
        return new Frame(frame.offset.add(origin.x * fanWeight, hover + (origin.y - .98) * fanWeight, 0),
                frame.pitch + player.getViewXRot(partial) * frame.stance,
                frame.bank + FlyingSwordFormation.bank(base, level + 1) * fanWeight, frame.stance);
    }

    private static Frame riding(Player player, float partial) {
        return new Frame(new Vec3(0, -.10, 0), 90 + player.getViewXRot(partial), 0, 1);
    }

    /** Reach the enlarged size during the rear descent, before the sword slides under the feet. */
    public static float swordScale(Player player, float partial) {
        checkWorld();
        var flight = FLIGHTS.get(player.getUUID());
        if (flight == null || !FlyingSwordFlight.canRide(player)) return 1;
        if (flight.stage == Stage.RIDING) return 1.25f;
        float progress = (float) ((player.level().getGameTime() + partial - flight.startedAt)
                / FlyingSwordFlight.LAUNCH_TICKS);
        return 1 + .25f * smooth((progress - .72f) / .18f);
    }

    public static Frame idle(double time) {
        return new Frame(new Vec3(0, .98 + Math.sin(time * .12) * .10, -.62), 0, 0, 0);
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

    /** World-oriented attachment at the hilt, following the same bank and pitch as the sword model. */
    public static Vec3 trailOffset(Frame frame, float yaw, float scale) {
        double bank = Math.toRadians(frame.bank);
        double pitch = Math.toRadians(frame.pitch);
        double tail = .50 * scale;
        double tailY = -tail * Math.cos(bank);
        var local = frame.offset.add(tail * Math.sin(bank), tailY * Math.cos(pitch), tailY * Math.sin(pitch));
        double angle = Math.toRadians(-yaw);
        return new Vec3(local.x * Math.cos(angle) + local.z * Math.sin(angle), local.y,
                -local.x * Math.sin(angle) + local.z * Math.cos(angle));
    }

    public static boolean isFlying(Player player) {
        checkWorld();
        return FLIGHTS.containsKey(player.getUUID()) && FlyingSwordFlight.canRide(player);
    }

    public static float stance(Player player, float partial) {
        if (FlyingSwordCuriosHandler.equippedSwordOf(player).isEmpty()) return 0;
        return frame(player, partial).stance;
    }

    public static float swordYaw(Player player, float partial) {
        checkWorld();
        float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        if (!FLIGHTS.containsKey(player.getUUID()) || !FlyingSwordFlight.canRide(player)) return bodyYaw;
        return Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot);
    }

    public static float bodyTurn(Player player, float bodyYaw, float partial) {
        return (Mth.wrapDegrees(bodyYaw - swordYaw(player, partial)) - 90) * stance(player, partial);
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
        float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        // The renderer turns the body sideways. Counter-turn the head toward the sword's heading.
        model.head.yRot += bodyTurn(player, bodyYaw, partial) * Mth.DEG_TO_RAD;
        model.hat.copyFrom(model.head);
        model.leftLeg.xRot = Mth.lerp(weight, model.leftLeg.xRot, 0);
        model.rightLeg.xRot = Mth.lerp(weight, model.rightLeg.xRot, 0);
        model.leftLeg.yRot = Mth.lerp(weight, model.leftLeg.yRot, 0);
        model.rightLeg.yRot = Mth.lerp(weight, model.rightLeg.yRot, 0);
        model.leftLeg.zRot = Mth.lerp(weight, model.leftLeg.zRot, 0);
        model.rightLeg.zRot = Mth.lerp(weight, model.rightLeg.zRot, 0);
        boolean keepAction = player.swinging || player.isUsingItem() || DragonManualThinking.isActive(player)
                || model.rightArmPose.isTwoHanded() || model.leftArmPose.isTwoHanded();
        for (HumanoidArm arm : HumanoidArm.values()) {
            var part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            if (!armBehind(player, model, arm)) {
                var armPose = arm == HumanoidArm.RIGHT ? model.rightArmPose : model.leftArmPose;
                if (!keepAction && armPose == HumanoidModel.ArmPose.ITEM) {
                    // Match vanilla's stationary item hold, removing walking and idle bobbing.
                    part.xRot = Mth.lerp(weight, part.xRot, -(float) Math.PI / 10);
                    part.yRot = Mth.lerp(weight, part.yRot, 0);
                    part.zRot = Mth.lerp(weight, part.zRot, 0);
                }
                continue;
            }
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            // Arms hang lower behind the back; the forward shoulder offset sinks them partly into the torso.
            part.xRot = Mth.lerp(weight, part.xRot, .20f);
            part.yRot = Mth.lerp(weight, part.yRot, 0);
            part.zRot = Mth.lerp(weight, part.zRot, -side * .62f);
            part.z = Mth.lerp(weight, part.z, -.25f);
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
            FlyingSwordFlightInput.reset();
            world = null;
        }
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
