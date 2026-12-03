package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Client-only choreography. All attacks remain on the normal player melee path. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordMeleeAnimation {
    private static final int COMBO_RESET = 24;
    private static final int SWORD_DELAY = 3;
    private static final Map<Player, Strike> STRIKES = new WeakHashMap<>();
    private static final Map<Player, Target> PENDING = new WeakHashMap<>();
    private static final Vec3 REST = new Vec3(.45, -.62, -.72);
    private static final Vec3 POINT = new Vec3(.18, -.24, -1.12);

    private record Target(int id, Vec3 aim) {}
    private record Strike(int step, int start, Target target) {}
    public record SwordPose(Vec3 position, Vec3 direction) {}

    private FlyingSwordMeleeAnimation() {}

    @SubscribeEvent
    public static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (event.isAttack() && mc.player != null && FlyingSwordFormation.isSword(mc.player.getMainHandItem())) {
            begin(mc.player, mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null);
        }
    }

    public static void observe(int playerId, int targetId) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(playerId) instanceof Player player && player != mc.player) {
            begin(player, mc.level.getEntity(targetId));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            STRIKES.clear();
            PENDING.clear();
            return;
        }
        for (var player : mc.level.players()) {
            if (!player.isAlive() || !FlyingSwordFormation.isSword(player.getMainHandItem())) {
                STRIKES.remove(player);
                PENDING.remove(player);
                continue;
            }
            Strike strike = STRIKES.get(player);
            if (strike != null && swordProgress(player, strike, 0) >= 1) {
                Target next = PENDING.remove(player);
                if (next != null) start(player, next, strike);
            }
        }
    }

    private static void begin(Player player, Entity target) {
        if (!player.isAlive() || player.isSpectator()) return;
        Vec3 aim = player.getEyePosition().add(player.getLookAngle().scale(2.35));
        Target view = new Target(target == null ? -1 : target.getId(),
                target == null ? aim : target.getBoundingBox().getCenter());
        Strike previous = STRIKES.get(player);
        if (previous != null && swordProgress(player, previous, 0) < 1) {
            PENDING.put(player, view);
        } else {
            start(player, view, previous);
        }
    }

    private static void start(Player player, Target target, Strike previous) {
        int step = previous != null && player.tickCount - previous.start < COMBO_RESET
                ? (previous.step + 1) % 3 : 0;
        STRIKES.put(player, new Strike(step, player.tickCount, target));
    }

    private static float elapsed(Player player, Strike strike, float partial) {
        return player.tickCount - strike.start + partial;
    }

    private static float armProgress(Player player, Strike strike, float partial) {
        return elapsed(player, strike, partial) / (strike.step == 2 ? 10f : 7f);
    }

    private static float swordProgress(Player player, Strike strike, float partial) {
        return (elapsed(player, strike, partial) - SWORD_DELAY) / (strike.step == 2 ? 13f : 9f);
    }

    public static SwordPose swordPose(Player player, Vec3 back, Vec3 restDirection, float partial) {
        Strike strike = STRIKES.get(player);
        if (strike == null || !FlyingSwordFormation.isSword(player.getMainHandItem())) return null;
        float t = swordProgress(player, strike, partial);
        if (t < 0 || t >= 1) return null;
        Vec3 origin = player.getPosition(partial);
        float yaw = Mth.rotLerp(partial, player.yRotO, player.getYRot());
        double rightSign = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
        Vec3 right = FlyingSwordFormation.worldOffset(new Vec3(rightSign, 0, 0), yaw);
        Entity target = player.level().getEntity(strike.target.id);
        Vec3 hit = target == null || target.isRemoved() ? strike.target.aim
                : target.getPosition(partial).add(0, target.getBbHeight() * .5, 0);
        if (hit.distanceToSqr(origin) > 36) hit = player.getEyePosition(partial).add(player.getViewVector(partial).scale(2.35));
        Vec3 launch;
        Vec3 exit;
        Vec3 point;
        Vec3 direction;
        if (strike.step == 2) {
            launch = origin.add(0, player.getEyeHeight() + .75, 0);
            exit = hit.add(0, 1, 0);
            if (t < .26) {
                point = lerp(back, launch, t / .26);
                direction = hit.subtract(launch);
            } else if (t < .52) {
                point = lerp(launch, hit, (t - .26) / .26);
                direction = hit.subtract(launch);
            } else if (t < .63) {
                point = hit;
                direction = hit.subtract(launch);
            } else if (t < .80) {
                point = lerp(hit, exit, (t - .63) / .17);
                direction = hit.subtract(launch).lerp(new Vec3(0, 1, 0), ease((t - .63) / .17));
            } else {
                point = lerp(exit, back, (t - .80) / .20);
                direction = back.subtract(exit).lerp(new Vec3(0, 1, 0), ease((t - .80) / .20));
            }
        } else {
            int sign = strike.step == 0 ? 1 : -1;
            launch = origin.add(right.scale(.72 * sign)).add(0, player.getEyeHeight() + .30, 0);
            exit = hit.add(right.scale(-.78 * sign)).add(0, -.65, 0);
            if (t < .23) {
                point = lerp(back, launch, t / .23);
                direction = hit.subtract(launch);
            } else if (t < .50) {
                point = lerp(launch, hit, (t - .23) / .27);
                direction = hit.subtract(launch);
            } else if (t < .70) {
                point = lerp(hit, exit, (t - .50) / .20);
                direction = exit.subtract(hit);
            } else {
                point = lerp(exit, back, (t - .70) / .30);
                direction = back.subtract(exit).lerp(new Vec3(0, 1, 0), ease((t - .70) / .30));
            }
        }
        double weight = ease(t / .16) * ease((1 - t) / .13);
        if (direction.lengthSqr() < 1.0e-6) direction = restDirection;
        return new SwordPose(point, restDirection.lerp(direction.normalize(), weight));
    }

    private static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static Vec3 lerp(Vec3 from, Vec3 to, double t) {
        return from.lerp(to, ease(t));
    }

    private static Vec3 handPose(int step, float t) {
        if (step == 2) {
            Vec3 raised = new Vec3(.24, .69, -.62);
            if (t < .30) return lerp(REST, POINT, t / .30);
            if (t < .60) return POINT;
            if (t < .76) return lerp(POINT, raised, (t - .60) / .16);
            return lerp(raised, REST, (t - .76) / .24);
        }
        int sign = step == 0 ? 1 : -1;
        Vec3 high = new Vec3(.65 * sign, .50, -.76);
        Vec3 low = new Vec3(-.57 * sign, -.56, -.93);
        if (t < .23) return lerp(REST, high, t / .23);
        if (t < .69) return lerp(high, low, (t - .23) / .46);
        return lerp(low, REST, (t - .69) / .31);
    }

    public static void pose(Player player, HumanoidModel<?> model, float partial) {
        Strike strike = STRIKES.get(player);
        if (strike == null || !FlyingSwordFormation.isSword(player.getMainHandItem())) return;
        float progress = armProgress(player, strike, partial);
        if (progress >= 1) return;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        var arm = left ? model.leftArm : model.rightArm;
        Vec3 hand = handPose(strike.step, progress);
        float weight = (float) (ease(progress / .16) * ease((1 - progress) / .20));
        // Aim the wrist from its actual shoulder in PlayerModel space: right is -X, up is -Y and forward is -Z.
        double dx = hand.x * (left ? 12 : -12) - arm.x;
        double dy = 2 - hand.y * 12 - arm.y;
        double dz = hand.z * 12 - arm.z;
        float pitch = (float) Math.atan2(-Math.hypot(dx, dz), dy);
        float yaw = (float) Math.atan2(-dx, -dz);
        arm.xRot = Mth.lerp(weight, arm.xRot, pitch);
        arm.yRot = Mth.lerp(weight, arm.yRot, yaw);
        arm.zRot = Mth.lerp(weight, arm.zRot, 0);
    }

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !FlyingSwordFormation.isSword(event.getItemStack())) return;
        event.setCanceled(true);
        if (player.isInvisible() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Strike strike = STRIKES.get(player);
        if (strike == null || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        float t = armProgress(player, strike, event.getPartialTick());
        if (t >= 1) return;
        Vec3 hand = handPose(strike.step, t);
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            int sign = left ? -1 : 1;
            // Keep the shoulder near the camera and turn the forearm through the gesture.
            // Only the third strike reaches into a brief point before the upward cue.
            double reach = strike.step == 2 ? ease(t / .30) * ease((.76 - t) / .16) : 0;
            pose.translate(hand.x * sign * .72, hand.y * .70 - .55, -.65 - .19 * reach);
            pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, sign * .25f, -.72f, .59f));
            pose.mulPose(Axis.ZP.rotationDegrees((float) (hand.x * sign * 26)));
            pose.mulPose(Axis.XP.rotationDegrees((float) (hand.y * 28)));
            pose.translate(sign * 5f / 16f, -10f / 16f, 0);
            if (left) renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            else renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } finally {
            pose.popPose();
        }
    }
}
