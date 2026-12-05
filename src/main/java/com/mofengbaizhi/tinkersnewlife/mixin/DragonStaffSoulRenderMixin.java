package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffSouls;
import com.mofengbaizhi.tinkersnewlife.client.handler.ModularStaffCastVisual;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ModularStaffRenderer;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class DragonStaffSoulRenderMixin {
    @org.spongepowered.asm.mixin.Unique
    private net.minecraft.world.entity.LivingEntity tnl$staffHolder;

    @org.spongepowered.asm.mixin.Unique
    private ModularStaffCastVisual.Frame tnl$modularStaffFrame;

    @org.spongepowered.asm.mixin.injection.Redirect(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;render" + ARGS))
    private void tnl$withHolder(ItemRenderer renderer, ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                MultiBufferSource buffers, int light, int overlay, BakedModel model,
                                net.minecraft.world.entity.LivingEntity holder, ItemStack originalStack,
                                ItemDisplayContext originalView, boolean originalLeft, PoseStack originalPose,
                                MultiBufferSource originalBuffers, net.minecraft.world.level.Level level,
                                int originalLight, int originalOverlay, int seed) {
        var previous = tnl$staffHolder;
        var previousFrame = tnl$modularStaffFrame;
        tnl$staffHolder = holder;
        try {
            tnl$modularStaffFrame = null;
            if (holder instanceof Player && stack.getItem() instanceof ModularStaffItem
                    && (view.firstPerson() || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
                var arm = left ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
                var hand = arm == holder.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                tnl$modularStaffFrame = ModularStaffCastVisual.sample(holder, hand);
            }
            renderer.render(stack, view, left, pose, buffers, light, overlay, model);
        } finally {
            tnl$staffHolder = previous;
            tnl$modularStaffFrame = previousFrame;
        }
    }

    @Inject(method = {"render" + ARGS, "m_115143_" + ARGS}, at = @At("HEAD"), cancellable = true, remap = false)
    private void tnl$renderModularCast(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (stack.getItem() instanceof ModularStaffItem
                && ModularStaffRenderer.render(
                        stack, view, left, pose, buffers, light, overlay, tnl$modularStaffFrame)) ci.cancel();
    }

    private static final String ARGS = "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V";

    @Inject(method = "render" + ARGS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 1), remap = false, require = 0)
    private void tnl$soulEffects(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        DragonStaffSouls.enqueue(stack, view, pose, tnl$staffHolder);
    }

    @Inject(method = "m_115143_" + ARGS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;m_85849_()V", ordinal = 1), remap = false, require = 0)
    private void tnl$soulEffectsSrg(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        DragonStaffSouls.enqueue(stack, view, pose, tnl$staffHolder);
    }
}
