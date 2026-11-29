package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
        return new Frame(ATTACK, ramp(progress, 0, .20F) - ramp(progress, .20F, .42F),
                ramp(progress, .20F, .42F) - ramp(progress, .46F, 1), 0);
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
            pose.translate(side * (.56F + .15F * wind - .42F * hit),
                    -.52F - .6F * equip + .14F * wind + .03F * hit, -.72F + .10F * wind - .27F * hit);
            pose.mulPose(Axis.YP.rotationDegrees(side * (34 * wind - 68 * hit)));
            pose.mulPose(Axis.ZP.rotationDegrees(side * (18 * wind - 35 * hit)));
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
            arm.xRot = -.12F - 1.00F * wind - .95F * hit;
            arm.yRot = side * (-.88F * wind + .94F * hit);
            arm.zRot = side * (.12F + .20F * wind - .14F * hit);
        }
    }

    public static void thirdPersonItem(PoseStack pose, LivingEntity entity, ItemStack stack,
                                       ItemDisplayContext context, Frame frame) {
        int side = entity.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        if (frame.action() == RECALL) {
            // The raised arm and vanilla hand grip both rotate about X: X remains horizontal.
            alignShaft(pose, entity, stack, context, new Vector3f(side, 0, 0), frame.charge());
        } else if (frame.action() == COMMAND) {
            // Undo the grip and planted arm's X rotation to hold the shaft upright at contact.
            float x = 1.5707964F - (-.55F - .80F * frame.windup() + .78F * frame.strike());
            alignShaft(pose, entity, stack, context, new Vector3f(0, -Mth.cos(x), Mth.sin(x)),
                    Math.max(frame.windup(), frame.strike()));
        }
    }

    /** Rotate the posed model's +Y shaft, preserving its existing display translation and scale. */
    private static void alignShaft(PoseStack pose, LivingEntity entity, ItemStack stack,
                                   ItemDisplayContext context, Vector3f direction, float weight) {
        if (weight <= 0) return;
        var model = Minecraft.getInstance().getItemRenderer().getModel(stack, entity.level(), entity, 0);
        PoseStack display = new PoseStack();
        model.getTransforms().getTransform(context).apply(entity.getMainArm() == HumanoidArm.LEFT, display);
        Vector3f shaft = display.last().pose().transformDirection(new Vector3f(0, 1, 0));
        if (shaft.lengthSquared() < 1.0E-6F) return;
        Quaternionf adjustment = new Quaternionf().rotationTo(shaft.normalize(), direction);
        pose.mulPose(new Quaternionf().slerp(adjustment, weight));
    }
}
