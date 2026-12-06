package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class SlimeTrapRenderer extends EntityRenderer<SlimeTrap> {
    private static final ResourceLocation FACE = new ResourceLocation("tinkersnewlife", "textures/entity/slime_trap_sky_face_offset.png");
    private static final ResourceLocation SKY_SLIME = new ResourceLocation("tconstruct", "sky_slime");
    public SlimeTrapRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(SlimeTrap trap) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
    }

    @Override public void render(SlimeTrap trap, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean sprung = trap.sprung();
        float width = sprung ? trap.width() : 1F;
        float height = sprung ? .65F * Math.min(1F, (trap.springAge() + partial) / 4F) : .025F;
        var skySlime = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(SKY_SLIME);
        var state = sprung ? (skySlime == null ? Blocks.SLIME_BLOCK : skySlime).defaultBlockState()
                : Block.stateById(trap.camouflage());
        if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return;
        pose.pushPose();
        pose.translate(-width / 2, 0, -width / 2);
        pose.scale(width, height, width);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        if (!sprung) drawCamouflageFace(pose, buffers, width, height, light);
    }

    private static void drawCamouflageFace(PoseStack pose, MultiBufferSource buffers, float width, float height, int light) {
        var surface = pose.last();
        var vertices = buffers.getBuffer(RenderType.entityTranslucent(FACE));
        float half = width / 2;
        for (int i = 0; i < 4; i++) {
            int u = i == 1 || i == 2 ? 1 : 0;
            int v = i >= 2 ? 1 : 0;
            vertices.vertex(surface.pose(), u == 0 ? -half : half, height + .002F, v == 0 ? -half : half)
                    .color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(surface.normal(), 0, 1, 0).endVertex();
        }
    }
}
