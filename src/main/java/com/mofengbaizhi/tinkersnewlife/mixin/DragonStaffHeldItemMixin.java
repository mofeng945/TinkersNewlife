package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffAnimation;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class DragonStaffHeldItemMixin {
    @Inject(method = {"renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "m_269530_(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V"}, at = @At("HEAD"), remap = false, cancellable = true)
    private void tinkersnewlife$staffItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                        boolean left, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking.isCultivation(player)) {
            HumanoidArm working = com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking.workingArm(player);
            ItemDisplayContext workingContext = working == HumanoidArm.RIGHT
                    ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            if (context == workingContext) {
                ci.cancel();
                return;
            }
        }
        if (!(stack.getItem() instanceof DragonStaffItem)) return;
        ItemDisplayContext main = entity.getMainArm() == HumanoidArm.RIGHT
                ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (context != main) return;
        var frame = DragonStaffAnimation.frame(entity, Minecraft.getInstance().getFrameTime());
        if (frame != null) DragonStaffAnimation.thirdPersonItem(pose, entity, stack, context, frame);
    }
}
