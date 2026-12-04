package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capture the actual material model after the display-context and broken-model transforms. */
@Mixin(ItemRenderer.class)
abstract class FlyingSwordEdgeFlowMixin {
    private static final String RENDER = "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V";
    @Inject(method = {"render" + RENDER, "m_115143_" + RENDER}, at = {
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 1),
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;m_85849_()V", ordinal = 1)
    }, remap = false, require = 0)
+    private void tnl$edgeFlow(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (!(stack.getItem() instanceof FlyingSwordItem) || model.isCustomRenderer()) return;
        // Forge has already resolved the display-context model into the model argument.
        // Flying swords are non-block items and use the direct render passes.
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            if (!pass.getRenderTypes(stack, true).isEmpty()) {
                FlyingSwordEdgeFlow.enqueue(stack, view, pass, pose, buffers);
            }
        }
    }
}
