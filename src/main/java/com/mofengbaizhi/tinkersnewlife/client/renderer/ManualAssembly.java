package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.client.handler.CultivationManualModels;
import com.mofengbaizhi.tinkersnewlife.client.handler.DragonStaffMaterialColors;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;

import java.util.List;

/** The manipulating hand and each manual's parts share one contact and placement path. */
public final class ManualAssembly {
    private static final float START = .14f;
    private static final float PLAYER_SCALE = .9375f;
    private static final ItemStack RENDER_TOKEN = new ItemStack(Items.PAPER);
    private static final Vec3[] SPREAD = {
            new Vec3(-.15, .20, -.03), new Vec3(.30, .08, .03),
            new Vec3(-.21, -.04, -.02), new Vec3(.28, -.13, .02), new Vec3(-.08, -.28, 0)
    };
    // Centers of the opaque pixels in the existing 32x32 flying-sword layers.
    private static final Vec3[] CENTERS = {
            new Vec3(.25, .25, 0), new Vec3(-.046875, -.046875, 0),
            new Vec3(-.25, -.078125, 0), new Vec3(-.078125, -.25, 0), new Vec3(-.328125, -.328125, 0)
    };
    private static final float[] ROTATIONS = {-18, 24, -24, 27, -12};

    public enum Design {
        SWORD(.76f, .48f, 0, SPREAD, CENTERS, ROTATIONS),
        DRAGON(.42f, .30f, -.49f,
                new Vec3[]{new Vec3(-.37, .03, 0), new Vec3(.48, -.05, .02), new Vec3(.40, .20, -.02)},
                new Vec3[]{new Vec3(.015625, .713125, .19), new Vec3(.05, -.4396875, 0),
                        new Vec3(.04834375, -.529375, .0003125)},
                new float[]{-18, 24, -24});

        final float scale, worldScale, modelY, step;
        final Vec3[] spread, centers;
        final float[] rotations;

        Design(float scale, float worldScale, float modelY, Vec3[] spread, Vec3[] centers, float[] rotations) {
            this.scale = scale;
            this.worldScale = worldScale;
            this.modelY = modelY;
            this.spread = spread;
            this.centers = centers;
            this.rotations = rotations;
            this.step = .66f / spread.length;
        }
    }

    private ManualAssembly() {}

    private static Design design(Player player) {
        return DragonManualThinking.isCultivation(player) ? Design.SWORD : Design.DRAGON;
    }

    public static float blend(float time) {
        return smooth(time / .12f) * (1 - smooth((time - .88f) / .12f));
    }

    private static float placement(float time, int part, Design design) {
        return smooth(((time - START) / design.step - part - .28f) / .52f);
    }

    public static Vec3 partPosition(float time, int part, Design design) {
        return design.spread[part].scale(1 - placement(time, part, design));
    }

    private static float partAngle(float time, int part, Design design) {
        return design.rotations[part] * (1 - placement(time, part, design));
    }

    private static Vec3 center(float time, int part, Design design) {
        double angle = partAngle(time, part, design) * Mth.DEG_TO_RAD;
        Vec3 pivot = design.centers[part];
        Vec3 rotated = new Vec3(pivot.x * Math.cos(angle) - pivot.y * Math.sin(angle),
                pivot.x * Math.sin(angle) + pivot.y * Math.cos(angle), pivot.z);
        return partPosition(time, part, design).add(rotated);
    }

    private static Vec3 rest(HumanoidArm arm) {
        return new Vec3(arm == HumanoidArm.RIGHT ? .47 : -.47, -.38, .28);
    }

    private static Vec3 contact(float time, int part, HumanoidArm arm, Design design) {
        return center(time, part, design).add(arm == HumanoidArm.RIGHT ? .055 : -.055, -.025, .10);
    }

    public static Vec3 handPosition(float time, HumanoidArm arm, Design design) {
        Vec3 rest = rest(arm);
        if (time < START) return rest;
        float cursor = (time - START) / design.step;
        if (cursor >= design.spread.length) {
            return contact(START + design.step * design.spread.length, design.spread.length - 1, arm, design)
                    .lerp(rest, smooth((time - START - design.step * design.spread.length) / .09f));
        }
        int part = Mth.clamp((int) cursor, 0, design.spread.length - 1);
        float phase = cursor - part;
        Vec3 previous = part == 0 ? rest : contact(time, part - 1, arm, design);
        Vec3 target = contact(time, part, arm, design);
        // Reach first, then remain against the same part throughout its entire placement.
        return previous.lerp(target, smooth(phase / .28f));
    }

    public static void draw(float time, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers,
                            boolean firstPerson, Design design) {
        float visible = smooth(time / .10f) * (1 - smooth((time - .92f) / .08f));
        if (visible < .001f) return;
        var minecraft = Minecraft.getInstance();
        List<BakedModel> dragonParts = design == Design.DRAGON ? DragonStaffMaterialColors.woodenAssembly(
                minecraft.getModelManager().getModel(DragonStaffMaterialColors.STUDY_MODEL)) : List.of();
        if (design == Design.DRAGON && dragonParts.size() != design.spread.length) return;
        pose.pushPose();
        try {
            float side = arm == HumanoidArm.RIGHT ? 1 : -1;
            pose.translate(side * .10, 0, 0);
            float scale = firstPerson ? design.scale : design.worldScale;
            pose.scale(scale, scale, scale);
            for (int part = 0; part < design.spread.length; part++) {
                pose.pushPose();
                try {
                    Vec3 position = partPosition(time, part, design);
                    pose.translate(position.x, position.y, position.z);
                    pose.mulPose(Axis.ZP.rotationDegrees(partAngle(time, part, design)));
                    pose.scale(visible, visible, visible);
                    pose.translate(0, design.modelY, 0);
                    if (design == Design.DRAGON) DragonManualThinking.glow(pose, time, part, visible);
                    var model = design == Design.DRAGON ? dragonParts.get(part)
                            : minecraft.getModelManager().getModel(CultivationManualModels.PARTS.get(part));
                    minecraft.getItemRenderer().render(RENDER_TOKEN, ItemDisplayContext.NONE, false, pose, buffers,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
                } finally {
                    pose.popPose();
                }
            }
        } finally {
            pose.popPose();
        }
    }

    public static void renderHand(RenderHandEvent event, LocalPlayer player, float time, HumanoidArm arm) {
        if (player.isInvisible()
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        Design design = design(player);
        Vec3 hand = handPosition(time, arm, design);
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float participation = blend(time);
        Vec3 restingGrip = new Vec3(side * .35, -.39, -.77);
        Vec3 target = new Vec3(side * .10 + hand.x * design.scale, .03 + hand.y * design.scale,
                -1.12 + hand.z * design.scale);
        Vec3 wrist = restingGrip.lerp(target, participation);
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(wrist.x, wrist.y, wrist.z);
            pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, side * .18f, -.42f, .89f));
            float gesture = Mth.sin(Mth.clamp((time - START) / design.step, 0, design.spread.length) * Mth.TWO_PI);
            pose.mulPose(Axis.ZP.rotationDegrees(side * gesture * 9 * participation));
            pose.translate(side * 5f / 16f, -10f / 16f, 0);
            DragonManualThinking.renderNeutralHand(renderer, player, arm, pose,
                    event.getMultiBufferSource(), event.getPackedLight());
        } finally {
            pose.popPose();
        }
    }

    private static float shoulderY(Player player) {
        boolean slim = player instanceof net.minecraft.client.player.AbstractClientPlayer client
                && "slim".equals(client.getModelName());
        if (player.isCrouching()) return 5.2f;
        return slim ? 2.5f : 2f;
    }

    public static Vec3 worldOrigin(Player player, float time, HumanoidArm arm) {
        Design design = design(player);
        Vec3 hand = handPosition(time, arm, design);
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        double crouchOffset = player.isCrouching() ? -.125 : 0;
        Vec3 shoulder = new Vec3(-side * 5 / 16.0 * PLAYER_SCALE,
                (1.501 - shoulderY(player) / 16.0) * PLAYER_SCALE + crouchOffset,
                player.isCrouching() ? -4 / 16.0 * PLAYER_SCALE : 0);
        double height = player.getEyeHeight() - .36;
        double dx = -(side * .10 + hand.x * design.worldScale) - shoulder.x;
        double dy = height + hand.y * design.worldScale - shoulder.y;
        double reach = 10 / 16.0 * PLAYER_SCALE;
        // Keep the contact on the palm's reach sphere by moving the thought display in depth.
        double depth = shoulder.z + Math.sqrt(Math.max(.0025, reach * reach - dx * dx - dy * dy));
        return new Vec3(0, height, depth + hand.z * design.worldScale);
    }

    public static void pose(Player player, HumanoidModel<?> model, float time, HumanoidArm workingArm) {
        float weight = blend(time);
        var working = workingArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        var holding = workingArm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        Design design = design(player);
        Vec3 hand = handPosition(time, workingArm, design);
        float side = workingArm == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 origin = worldOrigin(player, time, workingArm);
        double crouchOffset = player.isCrouching() ? -.125 : 0;
        working.x = Mth.lerp(weight, working.x, -side * 5);
        working.y = Mth.lerp(weight, working.y, shoulderY(player));
        working.z = Mth.lerp(weight, working.z, player.isCrouching() ? 4 : 0);
        // Invert the player renderer's scale, flipped Y/Z axes and feet translation.
        double targetX = -(side * .10 + hand.x * design.worldScale) / PLAYER_SCALE * 16;
        double targetY = (1.501 - (origin.y + hand.y * design.worldScale - crouchOffset) / PLAYER_SCALE) * 16;
        double targetZ = -(origin.z - hand.z * design.worldScale) / PLAYER_SCALE * 16;
        double dx = targetX - working.x, dy = targetY - working.y, dz = targetZ - working.z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        float pitch = -(float) Math.acos(Mth.clamp(dy / length, -1, 1));
        float yaw = (float) Math.atan2(-dx, -dz);
        working.xRot = Mth.rotLerp(weight, working.xRot * Mth.RAD_TO_DEG, pitch * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        working.yRot = Mth.rotLerp(weight, working.yRot * Mth.RAD_TO_DEG, yaw * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        working.zRot = Mth.lerp(weight, working.zRot, 0);
        holding.xRot = Mth.lerp(weight, holding.xRot, -1.10f);
        holding.yRot = Mth.lerp(weight, holding.yRot, side * -.20f);
        holding.zRot = Mth.lerp(weight, holding.zRot, side * -.18f);
        model.head.xRot += .12f * weight;
        model.hat.copyFrom(model.head);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
