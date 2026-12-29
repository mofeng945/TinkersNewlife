package com.mofengbaizhi.starall_lib.api.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.RandomSource;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import java.util.function.Predicate;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.event.RenderHandEvent;

public final class HeldBook {
    private final List<BakedQuad> leftCover = new ArrayList<>();
    private final List<BakedQuad> rightCover = new ArrayList<>();
    private final List<BakedQuad> leaf = new ArrayList<>();
    private ItemStack heldStack = ItemStack.EMPTY;
    @FunctionalInterface
    public interface Page {
        void draw(GuiGraphics graphics);
    }

    @FunctionalInterface
    public interface Binding {
        void draw(GuiGraphics graphics, int start, boolean leaf);
    }

    private Binding customBinding;
    private final ResourceLocation spread;
    private final ResourceLocation cover;
    private long openedAt;
    private long turnedAt;
    private int direction;
    private Page previousLeft;
    private Page previousRight;
    private Page movingFront;
    private TextureAtlasSprite binding;

    public HeldBook(ResourceLocation spread, ResourceLocation cover) {
        this.spread = spread;
        this.cover = cover;
    }

    public static void hideMainHand(RenderHandEvent event, boolean visible) {
        if (visible && event.getHand() == InteractionHand.MAIN_HAND) event.setCanceled(true);
    }

    public void open() {
        leftCover.clear();
        rightCover.clear();
        leaf.clear();
        heldStack = ItemStack.EMPTY;
        binding = null;
        customBinding = null;
        openedAt = Util.getMillis();
        direction = 0;
        previousLeft = previousRight = movingFront = null;
    }

    public void openWithBinding(Binding skin) {
        open();
        customBinding = skin;
    }

    public void open(ItemStack equipped) {
        open();
        if (equipped.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        var model = minecraft.getItemRenderer().getModel(equipped, minecraft.level, minecraft.player, 0);
        var opened = model.applyTransform(ItemDisplayContext.HEAD, new PoseStack(), false);
        if (opened == null || opened.isCustomRenderer()) return;
        TextureAtlasSprite sprite = opened.getParticleIcon(ModelData.EMPTY);
        if (sprite != null && sprite.contents().name().getPath().contains("spell_book_models/")) binding = sprite;
        heldStack = equipped.copy();
        for (BakedQuad quad : opened.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
            float across = center(quad, 1) - 2;
            if (center(quad, 0) > 8.01f && across > 0) leaf.add(quad);
            else if (across < 0) leftCover.add(quad);
            else rightCover.add(quad);
        }
    }

    public void openWithBinding(Binding skin, ItemStack equipped) {
        openWithBinding(skin);
        heldStack = equipped.copy();
        var minecraft = Minecraft.getInstance();
        var model = minecraft.getItemRenderer().getModel(equipped, minecraft.level, minecraft.player, 0);
        var solid = model.applyTransform(ItemDisplayContext.NONE, new PoseStack(), false);
        for (BakedQuad quad : solid.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
            float depth = center(quad, 2);
            if (Math.abs(depth - 6.5f) < 0.01f || Math.abs(depth - 9.5f) < 0.01f) {
                if (depth < 8 && quad.getDirection() == net.minecraft.core.Direction.NORTH) {
                    rightCover.add(quad);
                    leaf.add(quad);
                } else if (depth > 8 && quad.getDirection() == net.minecraft.core.Direction.SOUTH) {
                    leftCover.add(quad);
                }
            } else if (depth >= 8) rightCover.add(quad);
            else leftCover.add(quad);
        }
    }

    private static float center(BakedQuad quad, int axis) {
        int[] vertices = quad.getVertices();
        float total = 0;
        for (int offset = axis; offset < vertices.length; offset += vertices.length / 4) {
            total += Float.intBitsToFloat(vertices[offset]);
        }
        return total * 4;
    }

    public void turn(int direction) {
        this.direction = Integer.signum(direction);
        movingFront = direction > 0 ? previousRight : previousLeft;
        turnedAt = Util.getMillis();
    }

    public void render(GuiGraphics graphics, int width, int height, Page left, Page right) {
        long now = Util.getMillis();
        float lift = smooth((now - openedAt) / 390f);
        float open = smooth((now - openedAt - 90) / 370f);
        float angle = Mth.lerp(open, 83f, 7f);
        float scale = Math.min(2f, Math.min(width / 350f, height / 280f));
        PoseStack pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(width * 0.5f, Mth.lerp(lift, height + 150 * scale, height * 0.46f), 60);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(lift, 37f, 3f)));
            pose.mulPose(Axis.ZP.rotationDegrees(-9f * (1 - lift)));
            drawHand(graphics);
            graphics.fill(-10, -105, 10, 105, 0xff46224d);
            for (int band = -78; band <= 78; band += 52) {
                graphics.fill(-11, band - 3, 11, band + 3, 0xffc58c42);
            }
            float progress = (now - turnedAt) / 245f;
            boolean flipping = direction != 0 && progress < 1 && open > 0.95f && movingFront != null;
            board(graphics, -1, angle, flipping && direction > 0 ? previousLeft : left);
            board(graphics, 1, angle, flipping && direction < 0 ? previousRight : right);
            if (flipping) {
                float rotation = direction * Mth.lerp(smooth(progress), -angle, angle - 180f);
                pose.pushPose();
                try {
                    pose.translate(0, 0, 4);
                    pose.mulPose(Axis.YP.rotationDegrees(rotation));
                    boolean back = progress > 0.5f;
                    int side = back ? -direction : direction;
                    if (back) pose.mulPose(Axis.YP.rotationDegrees(180));
                    pose.translate(-160, -112, 0);
                    int start = side < 0 ? 9 : 160;
                    if (customBinding != null) customBinding.draw(graphics, start, true);
                    else graphics.blit(spread, start, 10, 151, 191, start, 10, 151, 191, 320, 224);
                    pose.translate(0, 0, 1);
                    Page movingBack = direction > 0 ? left : right;
                    (back ? movingBack : movingFront).draw(graphics);
                } finally {
                    pose.popPose();
                }
            } else {
                previousLeft = left;
                previousRight = right;
                movingFront = null;
            }
        } finally {
            pose.popPose();
        }
    }

    public void poseArm(HumanoidModel<?> model, HumanoidArm side) {
        var arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float lift = smooth((Util.getMillis() - openedAt) / 390f);
        arm.xRot = Mth.lerp(lift, arm.xRot, -1.36f);
        arm.yRot = Mth.lerp(lift, arm.yRot, side == HumanoidArm.RIGHT ? -0.48f : 0.48f);
        arm.zRot = Mth.lerp(lift, arm.zRot, 0);
    }

    public void addPlayerLayer(PlayerRenderer renderer, Predicate<AbstractClientPlayer> active) {
        renderer.addLayer(new RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(renderer) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                               float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!active.test(player) || heldStack.isEmpty()) return;
                long now = Util.getMillis();
                float open = smooth((now - openedAt - 90) / 370f);
                float turn = smooth((now - turnedAt) / 245f);
                float page = direction < 0 ? 1 - turn : turn;
                pose.pushPose();
                try {
                    HumanoidArm side = player.getMainArm();
                    var arm = side == HumanoidArm.RIGHT ? getParentModel().rightArm : getParentModel().leftArm;
                    getParentModel().translateToHand(side, pose);
                    pose.translate(0, 0.625, 0);
                    pose.mulPose(new org.joml.Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot).conjugate());
                    pose.translate(0, -0.04, -0.09);
                    pose.mulPose(Axis.XP.rotationDegrees(42));
                    float angle = Mth.lerp(open, 82f, 10f);
                    drawHalf(pose, buffers, light, leftCover, angle, true);
                    drawHalf(pose, buffers, light, rightCover, -angle, false);
                    if (direction != 0 && turn < 1 && open > 0.9f) {
                        drawHalf(pose, buffers, light, leaf, Mth.lerp(page, -angle, angle - 180), false);
                    }
                } finally {
                    pose.popPose();
                }
            }
        });
    }

    private void drawHalf(PoseStack pose, MultiBufferSource buffers, int light, List<BakedQuad> quads,
                          float angle, boolean left) {
        pose.pushPose();
        try {
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            if (customBinding == null) {
                pose.mulPose(Axis.ZP.rotationDegrees(-90));
                pose.mulPose(Axis.YP.rotationDegrees(-90));
                pose.translate(-0.5, -0.125, -0.5);
            } else {
                pose.scale(0.64f, -0.64f, -0.64f);
                if (left) pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.translate(-2.5 / 16, -0.5, -0.5);
            }
            Minecraft.getInstance().getItemRenderer().renderQuadList(pose,
                    buffers.getBuffer(Sheets.cutoutBlockSheet()), quads, heldStack, light, OverlayTexture.NO_OVERLAY);
        } finally {
            pose.popPose();
        }
    }

    private static float smooth(float fraction) {
        float value = Mth.clamp(fraction, 0, 1);
        return value * value * (3 - 2 * value);
    }

    private void board(GuiGraphics graphics, int side, float angle, Page page) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        try {
            pose.mulPose(Axis.YP.rotationDegrees(-side * angle));
            pose.translate(-160, -112, 0);
            int start = side < 0 ? 0 : 160;
            pose.pushPose();
            try {
                pose.translate(0, 0, -13);
                if (binding == null) graphics.blit(cover, start, 4, 160, 212, 0, 0, 30, 47, 30, 47);
                else drawBinding(graphics, start);
            } finally {
                pose.popPose();
            }
            pose.pushPose();
            pose.translate(start, 211, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            graphics.fill(0, 0, 160, 13, 0xff652a67);
            graphics.fill(6, 0, 154, 9, 0xffd3ad76);
            graphics.fill(6, 4, 154, 5, 0xff987349);
            pose.popPose();
            pose.pushPose();
            pose.translate(160 + side * 158, 4, 0);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            graphics.fill(0, 0, 13, 208, 0xff582858);
            graphics.fill(0, 7, 9, 201, 0xffcba570);
            pose.popPose();
            if (customBinding != null) {
                customBinding.draw(graphics, start, false);
            } else if (binding == null) {
                graphics.blit(spread, start, 0, 160, 224, start, 0, 160, 224, 320, 224);
            } else {
                drawBinding(graphics, start);
                pose.translate(0, 0, 1);
                int paper = side < 0 ? 9 : 160;
                graphics.blit(spread, paper, 10, 151, 193, paper, 10, 151, 193, 320, 224);
            }
            pose.translate(0, 0, 1);
            page.draw(graphics);
        } finally {
            pose.popPose();
        }
    }

    private void drawBinding(GuiGraphics graphics, int left) {
        int atlasWidth = Math.round(64 / (binding.getU1() - binding.getU0()));
        int atlasHeight = Math.round(64 / (binding.getV1() - binding.getV0()));
        graphics.blit(binding.atlasLocation(), left, 4, 160, 212,
                binding.getU0() * atlasWidth, binding.getV0() * atlasHeight + 9,
                10, 7, atlasWidth, atlasHeight);
    }

    private static void drawHand(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || player.isInvisible() || player.isSpectator()
                || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int sign = right ? 1 : -1;
        PoseStack pose = graphics.pose();
        graphics.flush();
        pose.pushPose();
        try {
            pose.translate(0, 85, -45);
            pose.mulPose(Axis.ZP.rotationDegrees(180 - sign * 26));
            pose.mulPose(Axis.XP.rotationDegrees(-9));
            pose.scale(162, 162, 162);
            pose.translate(sign * 5.5f / 16f, -12f / 16f, 0);
            if (right) renderer.renderRightHand(pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, player);
            else renderer.renderLeftHand(pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, player);
            graphics.flush();
        } finally {
            pose.popPose();
        }
    }
}
