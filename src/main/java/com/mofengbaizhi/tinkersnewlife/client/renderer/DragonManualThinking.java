package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.handler.DragonStaffMaterialColors;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** The manual's client-side thought scene: no entity, held item or inventory change. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class DragonManualThinking {
    private static final Map<Integer, Scene> SCENES = new HashMap<>();
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(4096));
    private static final float[] APPEAR = {.06f, .22f, .38f};
    private static ClientLevel world;
    private static boolean renderingFirstPersonHand;

    private record Scene(Player player, long began, int duration, ItemStack renderToken,
                         boolean cultivation, net.minecraft.world.InteractionHand hand) {
        float progress(float partial) {
            return Mth.clamp((world.getGameTime() - began + partial) / duration, 0, 1);
        }
    }

    private DragonManualThinking() {}

    /** Main-thread entry point for the server's start/stop visual packet. */
    public static void start(int playerEntityId, int duration) {
        start(playerEntityId, duration, false, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    public static void startCultivation(int playerEntityId, int duration, net.minecraft.world.InteractionHand hand) {
        start(playerEntityId, duration, true, hand);
    }

    private static void start(int playerEntityId, int duration, boolean cultivation, net.minecraft.world.InteractionHand hand) {
        ClientLevel level = Minecraft.getInstance().level;
        if (world != level) {
            SCENES.clear();
            world = level;
        }
        if (duration <= 0) {
            SCENES.remove(playerEntityId);
        } else if (level != null && level.getEntity(playerEntityId) instanceof Player player) {
            // The token only selects the baked model. Its wood variants are resolved independently of tool stats.
            SCENES.put(playerEntityId, new Scene(player, level.getGameTime(), duration,
                    new ItemStack(ModItems.DRAGON_STAFF.get()), cultivation, hand));
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() == world) {
            SCENES.clear();
            world = null;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SCENES.isEmpty()) return;
        if (world != Minecraft.getInstance().level) {
            SCENES.clear();
            world = null;
            return;
        }
        long now = world.getGameTime();
        SCENES.values().removeIf(scene -> now - scene.began >= scene.duration || !scene.player.isAlive()
                || world.getEntity(scene.player.getId()) != scene.player
                || scene.cultivation && !scene.player.getItemInHand(scene.hand).is(ModItems.ANCIENT_CULTIVATION_PAGE.get()));
    }

    public static boolean isActive(Player player) {
        return sceneFor(player) != null;
    }

    public static boolean isCultivation(Player player) {
        Scene scene = sceneFor(player);
        return scene != null && scene.cultivation;
    }

    public static net.minecraft.world.InteractionHand readingHand(Player player) {
        Scene scene = sceneFor(player);
        return scene == null ? net.minecraft.world.InteractionHand.MAIN_HAND : scene.hand;
    }

    public static HumanoidArm workingArm(Player player) {
        HumanoidArm holding = readingHand(player) == net.minecraft.world.InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        return holding.getOpposite();
    }

    public static void renderWorkingHand(net.minecraftforge.client.event.RenderHandEvent event,
                                         net.minecraft.client.player.LocalPlayer player) {
        Scene scene = sceneFor(player);
        if (scene != null && scene.cultivation) {
            CultivationManualAssembly.renderHand(event, player, scene.progress(event.getPartialTick()), workingArm(player));
        }
    }

    public static void renderNeutralHand(PlayerRenderer renderer, net.minecraft.client.player.LocalPlayer player,
                                         HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean previous = renderingFirstPersonHand;
        renderingFirstPersonHand = true;
        try {
            if (arm == HumanoidArm.RIGHT) renderer.renderRightHand(pose, buffers, light, player);
            else renderer.renderLeftHand(pose, buffers, light, player);
        } finally {
            renderingFirstPersonHand = previous;
        }
    }

    /** Normalized thinking progress, or -1 when this player has no active scene. */
    public static float progress(Player player, float partial) {
        Scene scene = sceneFor(player);
        return scene == null ? -1 : scene.progress(partial);
    }

    private static Scene sceneFor(Player player) {
        if (world == null || player.level() != world || !player.isAlive()) return null;
        Scene scene = SCENES.get(player.getId());
        if (scene != null && scene.cultivation
                && !player.getItemInHand(scene.hand).is(ModItems.ANCIENT_CULTIVATION_PAGE.get())) return null;
        return scene != null && scene.player == player && scene.progress(0) < 1 ? scene : null;
    }

    /** Invoked after vanilla humanoid posing, before player sleeve and headwear transforms are copied. */
    public static void pose(Player player, HumanoidModel<?> model, float partial) {
        if (renderingFirstPersonHand) {
            model.rightArm.setRotation(0, 0, 0);
            model.leftArm.setRotation(0, 0, 0);
            return;
        }
        Scene scene = sceneFor(player);
        if (scene == null) return;
        float t = scene.progress(partial);
        if (scene.cultivation) {
            CultivationManualAssembly.pose(player, model, t, workingArm(player));
            return;
        }
        float blend = smooth(t / .12f) * (1 - smooth((t - .88f) / .12f));
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        var chin = right ? model.rightArm : model.leftArm;
        var support = right ? model.leftArm : model.rightArm;
        chin.xRot = Mth.lerp(blend, chin.xRot, -2.02f);
        chin.yRot = Mth.lerp(blend, chin.yRot, right ? -.67f : .67f);
        chin.zRot = Mth.lerp(blend, chin.zRot, 0);
        support.xRot = Mth.lerp(blend, support.xRot, -1.14f);
        support.yRot = Mth.lerp(blend, support.yRot, right ? .34f : -.34f);
        support.zRot = Mth.lerp(blend, support.zRot, right ? .62f : -.62f);
        model.head.xRot += .16f * blend;
        model.hat.copyFrom(model.head);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || SCENES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) return;
        var camera = event.getCamera();
        var renderer = mc.getItemRenderer();
        PoseStack pose = event.getPoseStack();
        float partial = event.getPartialTick();
        for (Scene scene : SCENES.values()) {
            Player player = scene.player;
            if (sceneFor(player) != scene || player.distanceToSqr(camera.getPosition()) > 48 * 48) continue;
            float t = scene.progress(partial);
            if (t >= 1) continue;


            boolean eye = camera.getEntity() == player && !camera.isDetached();
            if (eye) continue;
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
            pose.pushPose();
            try {
                Vec3 base = player.getPosition(partial).subtract(camera.getPosition());
                Vec3 origin = scene.cultivation
                        ? CultivationManualAssembly.worldOrigin(player, t, workingArm(player))
                        : new Vec3(0, player.getEyeHeight() + .32, .72);
                pose.translate(base.x, base.y + origin.y, base.z);
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.translate(0, 0, origin.z);
                if (scene.cultivation) pose.mulPose(Axis.YP.rotationDegrees(180));
                drawParts(scene, t, pose, false);
            } finally {
                pose.popPose();
            }
        }
        BUFFERS.endBatch();
    }

    public static void renderInHand(Player player, float partial, PoseStack pose) {
        var scene = sceneFor(player);
        if (scene == null) return;
        pose.pushPose();
        try {
            pose.translate(0, .03, scene.cultivation ? -1.12 : -1.58);
            drawParts(scene, scene.progress(partial), pose, true);
        } finally {
            pose.popPose();
            BUFFERS.endBatch();
        }
    }

    private static void drawParts(Scene scene, float t, PoseStack pose, boolean eye) {
        if (scene.cultivation) {
            CultivationManualAssembly.draw(t, workingArm(scene.player), pose, BUFFERS, eye);
            return;
        }
        var mc = Minecraft.getInstance();
        var renderer = mc.getItemRenderer();
        var model = mc.getModelManager().getModel(DragonStaffMaterialColors.STUDY_MODEL);
        var parts = DragonStaffMaterialColors.woodenAssembly(model);
        if (parts.size() != APPEAR.length) return;
                pose.translate(0, .035 * Mth.sin(t * Mth.TWO_PI), 0);
                pose.mulPose(Axis.YP.rotationDegrees(-18 + 34 * smooth(t)));
                float settle = smooth((t - .5f) / .27f);
                float exit = 1 - smooth((t - .9f) / .1f);
                for (int i = 0; i < APPEAR.length; i++) {
                    if (t <= APPEAR[i]) continue;
                    pose.pushPose();
                    try {
                        float apart = 1 - settle;
                        pose.translate((i == 0 ? 0 : i == 1 ? -.56 : .56) * apart,
                                (i == 0 ? -.06 : i == 1 ? -.10 : -.23) * apart,
                                (i == 0 ? -.16 : i == 1 ? .12 : -.08) * apart);
                        pose.mulPose(Axis.ZP.rotationDegrees((i == 0 ? 22 : i == 1 ? -33 : 32) * apart));
                        float scale = (eye ? .42f : .49f) * smooth((t - APPEAR[i]) / .09f) * exit;
                        if (scale < .001f) continue;
                        pose.scale(scale, scale, scale);
                        glow(pose, t, i, exit);
                         renderer.render(scene.renderToken, ItemDisplayContext.NONE, false, pose, BUFFERS,
                                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, parts.get(i));
                    } finally {
                        pose.popPose();
                    }
                }
    }

    private static final net.minecraft.client.renderer.RenderType GLOW = net.minecraft.client.renderer.RenderType.create(
            "tinkersnewlife:dragon_study_glow", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR,
            com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1024, false, false,
            net.minecraft.client.renderer.RenderType.CompositeState.builder()
                    .setShaderState(com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess.POSITION_COLOR_SHADER)
                    .setTransparencyState(com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess.LEQUAL_DEPTH_TEST)
                    .setCullState(com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess.NO_CULL)
                    .setWriteMaskState(com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess.COLOR_WRITE)
                    .createCompositeState(false));

    private static void glow(PoseStack pose, float time, int part, float exit) {
        var v = BUFFERS.getBuffer(GLOW);
        var m = pose.last().pose();
        float rise = smooth((time - APPEAR[part]) / .09f);
        float y = part == 0 ? 1.03f : part == 1 ? -.30f : .23f;
        for (int i = 0; i < 10; i++) {
            double a = time * 6 + i * Math.PI / 5 + part;
            float x = (float)Math.cos(a) * .28f, z = (float)Math.sin(a) * .28f;
            float yy = y + (float)Math.sin(a * 2) * .13f;
            float r = .026f + .012f * (float)Math.sin(a + time * 13);
            int alpha = (int)(rise * exit * (144 + 58 * Math.sin(a + time * 7)));
            v.vertex(m, x-r, yy, z).color(240, 175, 80, 0).endVertex();
            v.vertex(m, x, yy-r*2, z).color(255, 215, 127, alpha).endVertex();
            v.vertex(m, x+r, yy, z).color(240, 175, 80, 0).endVertex();
            v.vertex(m, x, yy+r*2, z).color(255, 237, 182, alpha).endVertex();
        }
    }

    private static float smooth(float value) {
        float x = Mth.clamp(value, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
