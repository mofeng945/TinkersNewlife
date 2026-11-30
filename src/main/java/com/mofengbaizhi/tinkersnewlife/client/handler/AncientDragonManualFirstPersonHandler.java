package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Draw the parchment in hand space without treating it as a filled map or creating map data. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class AncientDragonManualFirstPersonHandler {
    private static final ResourceLocation PAGE = new ResourceLocation(TinkersNewlife.MOD_ID,
            "textures/item/ancient_dragon_taming_manual_page.png");
    private static final float ASPECT = 832f / 1220f;
    private static PoseProvider poseProvider = (player, hand, partialTick) -> {
        float p = com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking.progress(player, partialTick);
        if (p < 0) return ReadingPose.IDLE;
        float phase = Math.min(Mth.clamp(p / .18f, 0, 1), Mth.clamp((1 - p) / .23f, 0, 1));
        float ease = phase * phase * (3 - 2 * phase);
        return new ReadingPose(0, -.10f * ease, 0, -8 * ease, 0, 0, .7f * ease);
    };

    private AncientDragonManualFirstPersonHandler() {}

    @FunctionalInterface
    public interface PoseProvider {
        ReadingPose sample(LocalPlayer player, InteractionHand hand, float partialTick);
    }

    /** Camera-space translation, local rotation in degrees, and a 0–1 free-hand lift. */
    public record ReadingPose(float pageX, float pageY, float pageZ,
                              float pagePitch, float pageYaw, float pageRoll, float supportHandLift) {
        public static final ReadingPose IDLE = new ReadingPose(0, 0, 0, 0, 0, 0, 0);
    }

    /** Install an optional client animation layer; the reading handler still owns the render event. */
    public static void setPoseProvider(PoseProvider provider) {
        poseProvider = provider;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderHeldManual(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isScoping() || !event.getItemStack().is(ModItems.ANCIENT_DRAGON_TAMING_MANUAL.get())) return;

        InteractionHand hand = event.getHand();
        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean twoHands = main && player.getOffhandItem().isEmpty();
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float tilt = 0.5f - 0.5f * Mth.cos(Mth.clamp(1.1f - event.getInterpolatedPitch() / 45f, 0, 1) * Mth.PI);
        float swing = event.getSwingProgress();
        float swingArc = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        float equip = event.getEquipProgress();
        float pageHeight = twoHands ? 0.88f : 0.51f;
        float pageWidth = pageHeight * ASPECT;
        ReadingPose animation = poseProvider.sample(player, hand, event.getPartialTick());

        event.setCanceled(true);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(animation.pageX(), animation.pageY(), animation.pageZ());
            Quaternionf pageRotation;
            if (twoHands) {
                // Vanilla map-like arc: lowering the camera raises the page and turns it toward the eye.
                pose.translate(0, .04f - equip * 1.2f - tilt * .50f + .10f * Mth.sin(swing * Mth.PI),
                        -.72f - swingArc * .40f);
                pageRotation = Axis.XP.rotationDegrees(-85 * tilt + 20 * swingArc);
            } else {
                // Stay on the owning side and leave the other equipped hand entirely to vanilla.
                pose.translate(side * (.40f - .20f * swingArc), -.18f - tilt * .29f - equip * 1.2f,
                        -.73f - swingArc * .15f);
                pageRotation = Axis.XP.rotationDegrees(-64 * tilt - 16 * swingArc)
                        .mul(Axis.YP.rotationDegrees(side * (-12 + 10 * swingArc)));
            }
            pageRotation.mul(Axis.YP.rotationDegrees(animation.pageYaw()))
                    .mul(Axis.XP.rotationDegrees(animation.pagePitch()))
                    .mul(Axis.ZP.rotationDegrees(animation.pageRoll()));
            pose.mulPose(pageRotation);

            if (!player.isInvisible() && minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
                Quaternionf backToHandSpace = new Quaternionf(pageRotation).conjugate();
                renderGrip(event, player, renderer, arm, pageWidth, pageHeight, 0, backToHandSpace);
                if (twoHands) renderGrip(event, player, renderer, arm.getOpposite(), pageWidth, pageHeight,
                        Mth.clamp(animation.supportHandLift(), 0, 1), backToHandSpace);
            }
            renderPage(event, pageWidth, pageHeight);
        } finally {
            pose.popPose();
        }
    }

    private static void renderGrip(RenderHandEvent event, LocalPlayer player, PlayerRenderer renderer,
                                   HumanoidArm arm, float width, float height, float lift, Quaternionf backToHandSpace) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            // Grip just outside the torn lower corners; keep the wrist behind the writing surface.
            pose.translate(side * (width * .5f + .045f), -height * .48f, -.055f);
            pose.mulPose(backToHandSpace);
            pose.translate(side * -lift * .07f, lift * .22f, lift * .27f);
            pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, side * .25f, -.45f - lift * .25f, .86f));
            pose.translate(side * 5f / 16f, -10f / 16f, 0);
            if (arm == HumanoidArm.RIGHT) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } finally {
            pose.popPose();
        }
    }

    private static void renderPage(RenderHandEvent event, float width, float height) {
        // Same vertex format as the vanilla map background. Transparent torn edges write no depth.
        VertexConsumer vertices = event.getMultiBufferSource().getBuffer(RenderType.text(PAGE));
        Matrix4f matrix = event.getPoseStack().last().pose();
        int light = event.getPackedLight();
        float x = width * .5f, y = height * .5f;
        vertices.vertex(matrix, -x,  y, 0).color(255, 255, 255, 255).uv(0, 0).uv2(light).endVertex();
        vertices.vertex(matrix, -x, -y, 0).color(255, 255, 255, 255).uv(0, 1).uv2(light).endVertex();
        vertices.vertex(matrix,  x, -y, 0).color(255, 255, 255, 255).uv(1, 1).uv2(light).endVertex();
        vertices.vertex(matrix,  x,  y, 0).color(255, 255, 255, 255).uv(1, 0).uv2(light).endVertex();
    }
}
