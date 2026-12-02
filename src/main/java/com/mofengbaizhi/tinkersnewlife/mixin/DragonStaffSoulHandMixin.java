package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffSouls;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class DragonStaffSoulHandMixin {
    @Inject(method = {"renderHandsWithItems", "m_109314_"}, at = @At("HEAD"), remap = false, require = 1)
    private void tnl$beginManualFrame(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                                     LocalPlayer player, int light, CallbackInfo ci) {
        com.mofengbaizhi.tinkersnewlife.client.handler.AncientDragonManualFirstPersonHandler.beginHandFrame();
    }

    @Inject(method = {"renderHandsWithItems", "m_109314_"}, at = @At("RETURN"), remap = false, require = 1)
    private void tnl$drawSoulOverlay(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                                     LocalPlayer player, int light, CallbackInfo ci) {
        DragonStaffSouls.flushHand();
        com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow.flushHand();
    }
}
