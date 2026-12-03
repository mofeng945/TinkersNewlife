package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;
import com.mofengbaizhi.tinkersnewlife.content.item.YoYoItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class YoYoHeldItemMixin {
    @Inject(method = {"renderItem", "m_269530_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void tnl$hideYoYoInHand(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                    boolean leftHand, PoseStack pose, MultiBufferSource buffers,
                                    int light, CallbackInfo ci) {
        if (!(stack.getItem() instanceof YoYoItem) || !(entity instanceof Player player)) return;
        if (context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return;
        YoYoEntity attack = YoYoEntity.findAttack(player);
        if (attack != null && leftHand == (attack.arm(player) == HumanoidArm.LEFT)) ci.cancel();
    }
}
