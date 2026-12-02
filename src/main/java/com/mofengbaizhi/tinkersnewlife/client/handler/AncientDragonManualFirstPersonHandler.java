package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ManualAssembly;
import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking;
import net.minecraft.world.item.ItemStack;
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
    private record Paper(ResourceLocation front, ResourceLocation reverse, String passagePrefix,
                         int[] textY, int inkColor) {}
    private static final Paper DRAGON = new Paper(
            TinkersNewlife.prefix("textures/item/ancient_dragon_taming_manual_localized.png"),
            TinkersNewlife.prefix("textures/item/ancient_dragon_taming_manual_reverse.png"),
            "item.tinkersnewlife.ancient_dragon_taming_manual.passage_", new int[]{79, 354, 426, 475}, 0x56514B);
    private static final Paper CULTIVATION = new Paper(
            TinkersNewlife.prefix("textures/item/ancient_cultivation_cyan_silhouette_page.png"),
            TinkersNewlife.prefix("textures/item/ancient_cultivation_cyan_reverse.png"),
            "item.tinkersnewlife.ancient_cultivation_page.passage_", new int[]{48, 360, 426, 505}, 0x293F3B);
    private static Paper cachedPaper;
    private static net.minecraft.locale.Language pageLanguage;
    private static net.minecraft.client.gui.Font pageFont;
    private static java.util.List<java.util.List<net.minecraft.util.FormattedCharSequence>> pageLines;
    private static final float ASPECT = 832f / 1220f;
    private static PoseProvider poseProvider = (player, hand, partialTick) -> {
        float p = DragonManualThinking.progress(player, partialTick);
        if (p < 0) return ReadingPose.IDLE;
        float ease = ManualAssembly.blend(p);
        HumanoidArm holding = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = holding == HumanoidArm.RIGHT ? 1 : -1;
        return new ReadingPose(side * .22f * ease, -.22f * ease, .12f * ease,
                -12 * ease, side * 12 * ease, side * -7 * ease, 0);
    };

    private static LocalPlayer reader;
    private static int readySince, openingTick;
    private static boolean held, openingStarted, rustled;
    private static Paper equippedPaper;
    private static boolean thinkingDrawn;

    public static void beginHandFrame() {
        thinkingDrawn = false;
    }

    private AncientDragonManualFirstPersonHandler() {}

    @SubscribeEvent
    public static void trackEquip(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var player = Minecraft.getInstance().player;
        Paper paper = player == null ? null : paperFor(player.getMainHandItem());
        boolean eligible = player != null && player.getOffhandItem().isEmpty() && paper != null;
        if (player != reader || eligible != held || paper != equippedPaper) {
            reader = player;
            held = eligible;
            equippedPaper = paper;
            readySince = player == null ? 0 : player.tickCount;
            openingStarted = rustled = false;
        }
        if (eligible && openingStarted && !rustled && player.tickCount - openingTick >= 4) {
            rustled = true;
            player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, .8f, 1f);
        }
    }

    private static Paper paperFor(ItemStack stack) {
        if (stack.is(ModItems.ANCIENT_DRAGON_TAMING_MANUAL.get())) return DRAGON;
        if (stack.is(ModItems.ANCIENT_CULTIVATION_PAGE.get())) return CULTIVATION;
        return null;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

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
        if (player == null || player.isScoping()) return;
        boolean thinking = DragonManualThinking.isActive(player);
        InteractionHand hand = event.getHand();
        Paper paper;
        if (thinking) {
            event.setCanceled(true);
            if (thinkingDrawn) return;
            thinkingDrawn = true;
            hand = DragonManualThinking.readingHand(player);
            paper = paperFor(player.getItemInHand(hand));
        } else {
            paper = paperFor(event.getItemStack());
        }
        if (paper == null) return;

        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean twoHands = main && player.getOffhandItem().isEmpty();
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float tilt = 0.5f - 0.5f * Mth.cos(Mth.clamp(1.1f - event.getInterpolatedPitch() / 45f, 0, 1) * Mth.PI);
        float swing = event.getSwingProgress();
        float swingArc = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        float equip = thinking ? 0 : event.getEquipProgress();
        float participation = thinking
                ? ManualAssembly.blend(DragonManualThinking.progress(player, event.getPartialTick())) : 0;
        float pageHeight = twoHands ? Mth.lerp(participation, .88f, .60f) : .51f;
        float pageWidth = pageHeight * ASPECT;
        ReadingPose animation = poseProvider.sample(player, hand, event.getPartialTick());
        float opening = 1f;
        if (twoHands && player == reader && held) {
            if (!openingStarted && (equip < .25f || player.tickCount - readySince >= 8)) {
                openingTick = player.tickCount;
                openingStarted = true;
            }
            opening = openingStarted ? Mth.clamp((player.tickCount - openingTick + event.getPartialTick()) / 22f, 0, 1) : 0;
        }
        float fold = (1 - smooth((opening - .16f) / .57f)) * 178f;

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
                if (twoHands && opening < 1f && !thinking) {
                    renderGrip(event, player, renderer, arm.getOpposite(), pageWidth, pageHeight, 0, backToHandSpace);
                    float reach = smooth(opening / .16f) * (1 - smooth((opening - .73f) / .27f));
                    renderGrip(event, player, renderer, arm, pageWidth, pageHeight, 0, backToHandSpace,
                            reach * (pageHeight * .48f + pageHeight * .5f * Mth.cos(fold * Mth.DEG_TO_RAD)),
                            reach * (.08f + pageHeight * .5f * Mth.sin(fold * Mth.DEG_TO_RAD)));
                } else {
                    renderGrip(event, player, renderer, arm, pageWidth, pageHeight, 0, backToHandSpace);
                    if (twoHands && !thinking) renderGrip(event, player, renderer, arm.getOpposite(), pageWidth, pageHeight,
                            Mth.clamp(animation.supportHandLift(), 0, 1), backToHandSpace);
                }
            }
            renderPage(event, paper, pageWidth, pageHeight, fold);
        } finally {
            pose.popPose();
        }
        DragonManualThinking.renderInHand(player, event.getPartialTick(), pose);
        DragonManualThinking.renderWorkingHand(event, player);
    }

    private static void renderGrip(RenderHandEvent event, LocalPlayer player, PlayerRenderer renderer,
                                   HumanoidArm arm, float width, float height, float lift, Quaternionf backToHandSpace) {
        renderGrip(event, player, renderer, arm, width, height, lift, backToHandSpace, 0, 0);
    }

    private static void renderGrip(RenderHandEvent event, LocalPlayer player, PlayerRenderer renderer,
                                   HumanoidArm arm, float width, float height, float lift, Quaternionf backToHandSpace,
                                   float offsetY, float offsetZ) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            // Grip just outside the torn lower corners; keep the wrist behind the writing surface.
            pose.translate(side * (width * .5f + .045f), -height * .48f + offsetY, -.055f + offsetZ);
            pose.mulPose(backToHandSpace);
            pose.translate(side * -lift * .07f, lift * .22f, lift * .27f);
            pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, side * .25f, -.45f - lift * .25f, .86f));
            pose.translate(side * 5f / 16f, -10f / 16f, 0);
            DragonManualThinking.renderNeutralHand(renderer, player, arm, pose,
                    event.getMultiBufferSource(), event.getPackedLight());
        } finally {
            pose.popPose();
        }
    }

    private static void renderPage(RenderHandEvent event, Paper paper, float width, float height, float fold) {
        var pose = event.getPoseStack();
        float x = width * .5f, y = height * .5f;
        // The folded flap exposes its blank reverse. Reveal the lower face first,
        // then reveal the upper face as it turns toward the reader.
        float lowerInk = smooth((158f - fold) / 108f);
        float upperInk = smooth((90f - fold) / 80f);
        drawHalf(event, paper, width, height, x, 0, -y, .5f, 1, 1, paper.textY.length, lowerInk);
        pose.pushPose();
        try {
            pose.mulPose(Axis.XP.rotationDegrees(fold));
            drawHalf(event, paper, width, height, x, y, 0, 0, .5f, 0, 1, upperInk);
        } finally { pose.popPose(); }
    }

    private static void drawHalf(RenderHandEvent event, Paper paper, float width, float height, float x,
                                 float top, float bottom, float vTop, float vBottom, int first, int end, float ink) {
        var pose = event.getPoseStack();
        if (ink < 1f) quad(event, paper.reverse, x, top, bottom, vTop, vBottom, 255);
        int alpha = Math.round(255 * ink);
        if (alpha < 5) return;
        pose.pushPose();
        try {
            pose.translate(0, 0, .0007);
            quad(event, paper.front, x, top, bottom, vTop, vBottom, alpha);
            drawWriting(event, paper, width, height, first, end, alpha);
        } finally { pose.popPose(); }
    }

    private static void drawWriting(RenderHandEvent event, Paper paper, float width, float height, int first, int end, int alpha) {
        var font = Minecraft.getInstance().font;
        var language = net.minecraft.locale.Language.getInstance();
        if (language != pageLanguage || font != pageFont || paper != cachedPaper || pageLines == null) {
            var lines = new java.util.ArrayList<java.util.List<net.minecraft.util.FormattedCharSequence>>();
            for (int i = 0; i < paper.textY.length; i++) {
                var passage = net.minecraft.network.chat.Component.translatable(paper.passagePrefix + (i + 1));
                lines.add(font.split(paper == CULTIVATION
                        ? com.mofengbaizhi.tinkersnewlife.client.renderer.CultivationManuscriptText.weather(passage.getString())
                        : passage, 195));
            }
            pageLines = java.util.List.copyOf(lines);
            pageFont = font;
            pageLanguage = language;
            cachedPaper = paper;
        }
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(-width * .5f, height * .5f, .0015);
            pose.scale(width / 416f * 1.65f, -height / 610f * 1.65f, 1);
            for (int i = first; i < end; i++) {
                float y = paper.textY[i] / 1.65f;
                for (var line : pageLines.get(i)) {
                    if (paper == CULTIVATION) {
                        com.mofengbaizhi.tinkersnewlife.client.renderer.CultivationManuscriptText.draw(
                                font, line, 50 / 1.65f, y, (alpha << 24) | paper.inkColor,
                                pose, event.getMultiBufferSource(), event.getPackedLight());
                    } else {
                        font.drawInBatch(line, 50 / 1.65f, y, (alpha << 24) | paper.inkColor, false, pose.last().pose(),
                                event.getMultiBufferSource(), net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, event.getPackedLight());
                    }
                    y += 11;
                }
            }
        } finally { pose.popPose(); }
    }

    private static void quad(RenderHandEvent event, ResourceLocation texture, float x, float top, float bottom, float uTop, float uBottom, int alpha) {
        VertexConsumer vertices = event.getMultiBufferSource().getBuffer(RenderType.text(texture));
        Matrix4f matrix = event.getPoseStack().last().pose();
        int light = event.getPackedLight();
        vertices.vertex(matrix, -x, top, 0).color(255, 255, 255, alpha).uv(0, uTop).uv2(light).endVertex();
        vertices.vertex(matrix, -x, bottom, 0).color(255, 255, 255, alpha).uv(0, uBottom).uv2(light).endVertex();
        vertices.vertex(matrix, x, bottom, 0).color(255, 255, 255, alpha).uv(1, uBottom).uv2(light).endVertex();
        vertices.vertex(matrix, x, top, 0).color(255, 255, 255, alpha).uv(1, uTop).uv2(light).endVertex();
    }
}
