package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemInHandRenderer.class)
abstract class SpearFirstPersonSwingMixin {
    /** Remove both vanilla swing translation and rotation; the hand render event supplies the jab. */
    @ModifyVariable(method = {"renderArmWithItem", "m_109371_"}, at = @At("HEAD"), argsOnly = true,
            ordinal = 2, remap = false, require = 1)
    private float tnl$replaceSpearSwing(float swing, net.minecraft.client.player.AbstractClientPlayer player,
                                       float partialTick, float pitch, net.minecraft.world.InteractionHand hand,
                                       float originalSwing, net.minecraft.world.item.ItemStack renderedStack) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND && player.getMainArm() == HumanoidArm.RIGHT
                && !player.isUsingItem() && renderedStack.getItem() instanceof SpearItem ? 0 : swing;
    }
}
