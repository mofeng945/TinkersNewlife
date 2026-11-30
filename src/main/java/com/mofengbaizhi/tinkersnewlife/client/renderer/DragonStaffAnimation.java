package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Client-only timelines; never apply damage or move dragons from a render hook. */
public final class DragonStaffAnimation {
    public static final int COMMAND = 0;
    public static final int RECALL = 1;
    private static final int ATTACK = 2;
    private static final int RECALL_HOLD_TICKS = 35;
    private static final int RECALL_END_TICK = 40;
    private static final int STOMP_END_TICK = 12;

    private record Playback(int action, int startTick, float duration) {}
    public record Frame(int action, float windup, float strike, float charge) {}

    private static final Map<LivingEntity, Playback> PLAYBACKS = new WeakHashMap<>();

    private DragonStaffAnimation() {}

    /** Invoke on the client thread after an authoritative action packet (0 command, 1 recall). */
    public static void start(LivingEntity entity, int action) {
        if (!entity.level().isClientSide) return;
        if (action == COMMAND || action == RECALL) {
            PLAYBACKS.put(entity, new Playback(action, entity.tickCount,
                    action == COMMAND ? STOMP_END_TICK : RECALL_END_TICK));
        }
    }

    public static boolean holdingStaff(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof DragonStaffItem;
    }

    /** Local clicks honor the same full-indicator threshold as server melee. */
    public static void beginAttack(Player player) {
        if (specialActionActive(player)) return;
        PLAYBACKS.put(player, new Playback(ATTACK, player.tickCount,
                Math.max(1.0F, player.getCurrentItemAttackStrengthDelay())));
    }

    public static boolean specialActionActive(LivingEntity entity) {
        Playback playback = PLAYBACKS.get(entity);
        return playback != null && playback.action() != ATTACK
                && entity.tickCount - playback.startTick() < playback.duration();
    }

    /** Remote players do not synchronize the indicator ticker, but do synchronize the swing. */
    public static void observe(Player player) {
        if (!holdingStaff(player)) {
            PLAYBACKS.remove(player);
        } else if (!(player instanceof LocalPlayer) && player.swinging
                && player.swingingArm == InteractionHand.MAIN_HAND && player.swingTime == 0) {
            beginAttack(player);
        }
    }

    public static Frame frame(LivingEntity entity, float partialTick) {
        if (!holdingStaff(entity)) {
            PLAYBACKS.remove(entity);
            return null;
        }
        Playback playback = PLAYBACKS.get(entity);
        if (playback == null) return null;
        float elapsed = Math.max(0, entity.tickCount - playback.startTick() + partialTick);
        if (elapsed >= playback.duration()) return null;
        if (playback.action() == RECALL) {
            float charge = ramp(elapsed, 0, 5) * (1 - ramp(elapsed, RECALL_HOLD_TICKS, RECALL_END_TICK));
            return new Frame(RECALL, 0, 0, charge);
        }
        if (playback.action() == COMMAND) {
            return new Frame(COMMAND, ramp(elapsed, 0, 3) - ramp(elapsed, 3, 5),
                    ramp(elapsed, 3, 5) - ramp(elapsed, 6, STOMP_END_TICK), 0);
        }
        // Follow the local indicator if vanilla reset it. Air/block clicks without a reset and
        // observers use the same attack-speed period measured from the accepted click/swing.
        float progress = elapsed / playback.duration();
        if (entity instanceof LocalPlayer player) progress = Math.min(progress, player.getAttackStrengthScale(partialTick));
        return new Frame(ATTACK, ramp(progress, 0, .24F) - ramp(progress, .24F, .42F),
                ramp(progress, .24F, .42F) - ramp(progress, .43F, 1), 0);
    }

    private static float ramp(float time, float start, float end) {
        float t = Mth.clamp((time - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static void firstPerson(PoseStack pose, Player player, ItemStack stack, ItemDisplayContext context,
                                   float equip, Frame frame) {
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float wind = frame.windup();
        float hit = frame.strike();
        float charge = frame.charge();
        if (frame.action() == COMMAND) {
            pose.translate(side * .56F, -.52F - .6F * equip + .46F * wind - .33F * hit, -.72F - .12F * hit);
            alignShaft(pose, player, stack, context, new Vector3f(0, 1, 0), Math.max(wind, hit));
        } else if (frame.action() == RECALL) {
            pose.translate(side * (.56F - .35F * charge), -.52F - .6F * equip + .10F * charge, -.72F - .28F * charge);
            alignShaft(pose, player, stack, context, new Vector3f(-side, 0, 0), charge);
        } else {
            pose.translate(side * (.56F + .12F * wind - .64F * hit),
                    -.52F - .6F * equip + .30F * wind - .15F * hit, -.72F + .06F * wind - .22F * hit);
            var shaft = new Vector3f(side * (.30F * wind - .88F * hit),
                    .94F * wind - .45F * hit, -.32F * (wind + hit));
            rollDuringSwing(pose, new Vector3f(shaft), side * wind, side * hit);
            alignShaft(pose, player, stack, context, shaft, Math.min(1, wind + hit));
        }
    }

    public static void thirdPersonArm(LivingEntity entity, ModelPart arm, Frame frame) {
        int side = entity.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float wind = frame.windup();
        float hit = frame.strike();
        float charge = frame.charge();
        if (frame.action() == RECALL) {
            arm.xRot = Mth.lerp(charge, arm.xRot, -1.18F);
            arm.yRot = Mth.lerp(charge, arm.yRot, 0);
            arm.zRot = Mth.lerp(charge, arm.zRot, 0);
        } else if (frame.action() == COMMAND) {
            float weight = Math.max(wind, hit);
            arm.xRot = Mth.lerp(weight, arm.xRot, -.55F) - .80F * wind + .78F * hit;
            arm.yRot *= 1 - weight;
            arm.zRot *= 1 - weight;
        } else {
            float weight = Math.min(1, wind + hit);
            Vector3f angles = attackArm(side, wind, hit);
            arm.xRot = Mth.lerp(weight, arm.xRot, angles.x);
            arm.yRot = Mth.lerp(weight, arm.yRot, angles.y);
            arm.zRot = Mth.lerp(weight, arm.zRot, angles.z);
        }
    }

    private static Vector3f attackArm(int side, float wind, float hit) {
        float mix = hit / Math.max(.001f, wind + hit);
        return new Vector3f(Mth.lerp(mix, -1.83F, -.95F),
                side * Mth.lerp(mix, -.28F, -.8F), side * Mth.lerp(mix, .63F, -.62F));
    }

    public static void thirdPersonItem(PoseStack pose, LivingEntity entity, ItemStack stack,
                                       ItemDisplayContext context, Frame frame) {
        int side = entity.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (frame.action() == RECALL) {
            alignShaft(pose, entity, stack, context, new Vector3f(-side, 0, 0), frame.charge());
        } else if (frame.action() == COMMAND) {
            float x = 1.5707964F - (-.55F - .80F * frame.windup() + .78F * frame.strike());
            alignShaft(pose, entity, stack, context, new Vector3f(0, -Mth.cos(x), Mth.sin(x)),
                    Math.max(frame.windup(), frame.strike()));
        } else {
            float wind = frame.windup(), hit = frame.strike();
            float weight = Math.min(1, wind + hit);
            Vector3f angles = attackArm(side, wind, hit);
            // In player-model coordinates +X is the right-handed player's left, +Y is down.
            // Map the desired skull direction back through the arm and vanilla hand attachment.
            Quaternionf hand = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x)
                    .rotateX(-Mth.HALF_PI).rotateY(Mth.PI);
            var shaft = new Vector3f(side * (-.38F * wind + .88F * hit), -.9F * wind + .45F * hit,
                    -.18F * wind - .40F * hit);
            hand.invert().transform(shaft);
            if (weight <= 0) return;
            // Rotate about the wrapped grip, not the item display origin: the latter
            // moves the grip away from the hand as the rotation unwinds.
            PoseStack display = new PoseStack();
            Minecraft.getInstance().getItemRenderer().getModel(stack, entity.level(), entity, 0)
                    .getTransforms().getTransform(context).apply(side < 0, display);
            var grip = display.last().pose().transformPosition(new Vector3f(0, (6.7f - 8f) / 16f, 0));
            pose.translate(grip.x, grip.y, grip.z);
            rollDuringSwing(pose, new Vector3f(shaft), -side * wind, -side * hit);
            alignShaft(pose, entity, stack, context, shaft, weight);
            pose.translate(-grip.x, -grip.y, -grip.z);
        }
    }

    /** Rotate the posed model's +Y shaft, preserving its existing display translation and scale. */
    private static void alignShaft(PoseStack pose, LivingEntity entity, ItemStack stack,
                                   ItemDisplayContext context, Vector3f direction, float weight) {
        if (weight <= 0 || direction.lengthSquared() < 1e-6F) return;
        var model = Minecraft.getInstance().getItemRenderer().getModel(stack, entity.level(), entity, 0);
        PoseStack display = new PoseStack();
        model.getTransforms().getTransform(context).apply(entity.getMainArm() == HumanoidArm.LEFT, display);
        Vector3f shaft = display.last().pose().transformDirection(new Vector3f(0, 1, 0));
        if (shaft.lengthSquared() < 1.0E-6F) return;
        Quaternionf adjustment = new Quaternionf().rotationTo(shaft.normalize(), direction.normalize());
        pose.mulPose(new Quaternionf().slerp(adjustment, weight));
    }

    private static void rollDuringSwing(PoseStack pose, Vector3f shaft, float wind, float hit) {
        if (shaft.lengthSquared() < 1e-6F) return;
        // Twist the grip as the staff crosses the body, then unwind during recovery.
        pose.mulPose(new Quaternionf().fromAxisAngleRad(shaft.normalize(),
                (-28F * wind + 58F * hit) * Mth.DEG_TO_RAD));
    }
}
