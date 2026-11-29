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
    private float tnl$replaceSpearSwing(float swing) {
        var player = Minecraft.getInstance().player;
        return player != null && player.getMainArm() == HumanoidArm.RIGHT
                && player.swingingArm == net.minecraft.world.InteractionHand.MAIN_HAND
                && !player.isUsingItem() && player.getMainHandItem().getItem() instanceof SpearItem ? 0 : swing;
    }
}
