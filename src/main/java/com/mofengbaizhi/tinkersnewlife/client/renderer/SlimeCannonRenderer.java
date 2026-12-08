package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public final class SlimeCannonRenderer extends EntityRenderer<SlimeCannon> {
    private static final ResourceLocation SLIME = new ResourceLocation("tconstruct", "textures/entity/ender_slime.png");
    private final SlimeModel<?> operator;

    public SlimeCannonRenderer(EntityRendererProvider.Context context) {
        super(context);
        operator = new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME));
    }

    @Override public ResourceLocation getTextureLocation(SlimeCannon cannon) { return SLIME; }

    @Override public void render(SlimeCannon cannon, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (cannon.inFlight()) return;
        var blocks = Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.translate(-.55, 0, -.55);
        pose.scale(1.1F, .28F, 1.1F);
        blocks.renderSingleBlock(Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();

        var rider = cannon.getFirstPassenger();
        float pitch = rider == null ? cannon.getXRot() : rider.getViewXRot(partial);
        float aim = rider == null ? yaw : rider.getViewYRot(partial);
        pose.pushPose();
        pose.translate(0, .58, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-aim));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(-.39, -.3, -.26);
        pose.scale(.78F, .60F, 1.8F);
        blocks.renderSingleBlock(Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING,
                net.minecraft.core.Direction.SOUTH), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();

        pose.pushPose();
        pose.translate(-.53, .92, -.24);
        pose.scale(-.36F, -.36F, .36F);
        operator.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SLIME)), light,
                OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        pose.popPose();
    }
}
