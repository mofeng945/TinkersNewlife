package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class SlimeCannonRenderer extends EntityRenderer<SlimeCannon> {
    private static final ResourceLocation SLIME = new ResourceLocation("tconstruct", "textures/entity/ender_slime.png");
    private static final Block CAST_IRON = Blocks.POLISHED_DEEPSLATE;
    private static final Block STEEL = Blocks.IRON_BLOCK;
    private static final Block COPPER = Blocks.WAXED_CUT_COPPER;
    private static final Block WOOD = Blocks.DARK_OAK_PLANKS;
    private static final double OPERATOR_SCALE = .90;

    private final SlimeModel<?> operator;
    private final SlimeModel<?> shell;
    private final ModelPart passengerHead;
    private final ModelPart passengerHat;

    public SlimeCannonRenderer(EntityRendererProvider.Context context) {
        super(context);
        operator = new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME));
        shell = new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME_OUTER));
        var playerModel = context.bakeLayer(ModelLayers.PLAYER);
        passengerHead = playerModel.getChild("head");
        passengerHat = playerModel.getChild("hat");
    }

    @Override public ResourceLocation getTextureLocation(SlimeCannon cannon) { return SLIME; }

    @Override public void render(SlimeCannon cannon, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (cannon.inFlight()) return;
        var rider = cannon.getFirstPassenger();
        float aim = rider == null ? yaw : rider.getViewYRot(partial);
        float pitch = rider == null ? cannon.getXRot() : rider.getViewXRot(partial);
        float recoilAge = cannon.recoilAge(partial);
        float recoil = recoilAge < 12 ? (float) (Math.cos(recoilAge * .66) * Math.pow(1 - recoilAge / 12, 2)) : 0F;
        float operatorBounce = recoilAge < 16
                ? (float) (Math.sin(recoilAge * .55) * Math.pow(1 - recoilAge / 16, 2)) : 0F;
        Parts parts = new Parts(pose, buffers, light);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-aim));
        carriage(parts);
        pose.pushPose();
        pose.translate(0, 0, -.40);
        seat(parts);
        pose.pushPose();
        pose.translate(0, Math.abs(operatorBounce) * .13, -.29 * operatorBounce);
        pose.translate(0, .49, -.94);
        pose.scale(1F + .16F * Math.abs(operatorBounce), 1F - .23F * Math.abs(operatorBounce),
                1F + .19F * Math.abs(operatorBounce));
        pose.translate(0, -.49, .94);
        drawOperator(parts);
        pose.popPose();
        pose.popPose();
        pose.pushPose();
        pose.translate(0, .68, .04);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(0, 0, -.23 * recoil);
        pose.scale(1 + .24F * recoil, 1 + .24F * recoil, 1 - .35F * recoil);
        barrel(parts);
        if (rider instanceof AbstractClientPlayer passenger) drawPassengerHead(parts, passenger);
        pose.popPose();
        pose.popPose();
    }

    private void drawPassengerHead(Parts p, AbstractClientPlayer passenger) {
        var pose = p.pose();
        pose.pushPose();
        pose.translate(0, -.20, .94);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(-.82F, -.82F, .82F);
        ResourceLocation skin = passenger.getSkinTextureLocation();
        passengerHead.render(pose, p.buffers().getBuffer(RenderType.entityCutoutNoCull(skin)),
                p.light(), OverlayTexture.NO_OVERLAY);
        if (passenger.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT)) {
            passengerHat.render(pose, p.buffers().getBuffer(RenderType.entityTranslucent(skin)),
                    p.light(), OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private static void carriage(Parts p) {
        for (int side : new int[]{-1, 1}) {
            p.box(CAST_IRON, side * .49, .12, -.39, .20, .24, 1.92);
            p.box(WOOD, side * .49, .055, -.39, .28, .11, 1.98);
            p.box(CAST_IRON, side * .44, .38, .04, .21, .47, .64);
            p.box(CAST_IRON, side * .41, .59, .04, .24, .28, .39);
            p.box(STEEL, side * .56, .68, .04, .15, .25, .25);
            p.box(COPPER, side * .63, .68, .04, .05, .13, .13);
            for (double z : new double[]{-.85, -.35, .36}) {
                p.box(STEEL, side * .60, .165, z, .045, .085, .085);
            }
        }
        p.box(CAST_IRON, 0, .17, .38, 1.14, .16, .24);
    }

    private static void seat(Parts p) {
        p.box(CAST_IRON, 0, .20, -.83, 1.08, .16, .22);
        p.box(CAST_IRON, 0, .35, -.94, .60, .17, .54);
        p.box(WOOD, 0, .455, -.94, .59, .08, .50);
        p.box(CAST_IRON, 0, .57, -1.20, .60, .27, .075);
        p.box(COPPER, 0, .718, -1.20, .62, .055, .09);
    }

    private static void barrel(Parts p) {
        p.ring(CAST_IRON, .34, .07, .20, 1.30);
        p.ring(CAST_IRON, .39, .12, -.43, .48);
        p.ring(STEEL, .36, .09, .52, .065);
        p.ring(STEEL, .365, .09, .05, .10);
        p.ring(COPPER, .41, .105, -.35, .09);
        p.ring(STEEL, .405, .11, .88, .17);
        p.ring(COPPER, .36, .07, .765, .05);
        p.box(CAST_IRON, 0, 0, -.70, .49, .48, .105);
        p.box(STEEL, 0, 0, -.77, .27, .27, .09);
        p.box(COPPER, 0, .355, .39, .11, .08, .16);
    }

    private void drawOperator(Parts p) {
        var pose = p.pose();
        pose.pushPose();
        pose.translate(0, .49, -.94);
        pose.scale((float) -OPERATOR_SCALE, (float) -OPERATOR_SCALE, (float) OPERATOR_SCALE);
        pose.translate(0, -1.5, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        operator.renderToBuffer(pose, p.buffers().getBuffer(RenderType.entityCutoutNoCull(SLIME)),
                p.light(), OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        shell.renderToBuffer(pose, p.buffers().getBuffer(RenderType.entityTranslucentCull(SLIME)),
                p.light(), OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        pose.popPose();

        p.box(CAST_IRON, 0, .76, -.94, .49, .075, .47);
        for (int side : new int[]{-1, 1}) {
            p.box(COPPER, side * .115, .76, -.696, .204, .16, .065);
            p.box(Blocks.CYAN_CONCRETE, side * .115, .76, -.656, .143, .10, .030);
            p.box(Blocks.LIGHT_BLUE_CONCRETE, side * .115 - .032, .784, -.636, .04, .027, .017);
        }
    }

    private record Parts(PoseStack pose, MultiBufferSource buffers, int light) {
        private void box(Block block, double x, double y, double z, double width, double height, double depth) {
            pose.pushPose();
            pose.translate(x - width / 2, y - height / 2, z - depth / 2);
            pose.scale((float) width, (float) height, (float) depth);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose,
                    buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        private void ring(Block block, double radius, double wall, double z, double length) {
            double width = 2 * radius * Math.tan(Math.PI / 8);
            for (int i = 0; i < 8; i++) {
                pose.pushPose();
                pose.mulPose(Axis.ZP.rotationDegrees(i * 45));
                box(block, 0, radius - wall / 2, z, width, wall, length);
                pose.popPose();
            }
        }
    }
}
