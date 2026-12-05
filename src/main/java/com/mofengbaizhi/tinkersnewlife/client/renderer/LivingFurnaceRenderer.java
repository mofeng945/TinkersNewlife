package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;

public final class LivingFurnaceRenderer extends EntityRenderer<LivingFurnace> {
    public LivingFurnaceRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .42F;
    }

    @Override public void render(LivingFurnace furnace, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(-.5, 0, -.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                TinkerSmeltery.searedMelter.get().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(furnace, yaw, partial, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(LivingFurnace furnace) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
