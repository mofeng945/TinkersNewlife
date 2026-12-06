package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class SlimeTrapRenderer extends EntityRenderer<SlimeTrap> {
    public SlimeTrapRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(SlimeTrap trap) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
    }

    @Override public void render(SlimeTrap trap, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float width = trap.width();
        float height = trap.sprung() ? .65F * Math.min(1F, (trap.springAge() + partial) / 4F) : .025F;
        var state = trap.sprung() ? Blocks.SLIME_BLOCK.defaultBlockState() : Block.stateById(trap.camouflage());
        if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return;
        pose.pushPose();
        pose.translate(-width / 2, 0, -width / 2);
        pose.scale(width, height, width);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
