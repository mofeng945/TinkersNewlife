package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Capture the actual material model after the display-context and broken-model transforms. */
@Mixin(ItemRenderer.class)
abstract class FlyingSwordEdgeFlowMixin {
    private static final String RENDER = "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V";
    private static final String LISTS = "(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V";

    @Redirect(method = "render" + RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists" + LISTS), remap = false, require = 0)
    private void tnl$edgeFlow(ItemRenderer renderer, BakedModel actual, ItemStack rendered, int light, int overlay,
                              PoseStack pose, VertexConsumer vertices, ItemStack stack, ItemDisplayContext view,
                              boolean left, PoseStack originalPose, MultiBufferSource buffers,
                              int originalLight, int originalOverlay, BakedModel originalModel) {
        renderer.renderModelLists(actual, rendered, light, overlay, pose, vertices);
        FlyingSwordEdgeFlow.enqueue(rendered, view, actual, pose, buffers);
    }

    @Redirect(method = "m_115143_" + RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;m_115189_" + LISTS), remap = false, require = 0)
    private void tnl$edgeFlowSrg(ItemRenderer renderer, BakedModel actual, ItemStack rendered, int light, int overlay,
                                 PoseStack pose, VertexConsumer vertices, ItemStack stack, ItemDisplayContext view,
                                 boolean left, PoseStack originalPose, MultiBufferSource buffers,
                                 int originalLight, int originalOverlay, BakedModel originalModel) {
        renderer.renderModelLists(actual, rendered, light, overlay, pose, vertices);
        FlyingSwordEdgeFlow.enqueue(rendered, view, actual, pose, buffers);
    }
}
