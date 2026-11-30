package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffSouls;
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

@Mixin(ItemRenderer.class)
abstract class DragonStaffSoulRenderMixin {
    private static final String ARGS = "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V";

    @Inject(method = "render" + ARGS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 1), remap = false, require = 0)
    private void tnl$soulEffects(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        DragonStaffSouls.render(stack, view, pose, buffers);
    }

    @Inject(method = "m_115143_" + ARGS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;m_85849_()V", ordinal = 1), remap = false, require = 0)
    private void tnl$soulEffectsSrg(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        DragonStaffSouls.render(stack, view, pose, buffers);
    }
}
