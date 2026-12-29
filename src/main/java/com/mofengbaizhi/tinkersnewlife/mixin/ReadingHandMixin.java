package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.CodexInput;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ReadingHandMixin {
    @Inject(method = {"renderArmWithItem", "m_117184_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void tinkersnewlife$hideItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
            HumanoidArm side, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (side == entity.getMainArm() && CodexInput.reading(entity)) callback.cancel();
    }
}
