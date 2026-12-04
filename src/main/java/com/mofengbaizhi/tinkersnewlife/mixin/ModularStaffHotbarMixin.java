package com.mofengbaizhi.tinkersnewlife.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ModularStaffRenderer;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class ModularStaffHotbarMixin {
    @WrapOperation(method = {"renderSlot", "m_280585_"}, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;renderItem" + ITEM_ARGS),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;m_280638_" + ITEM_ARGS)
    }, remap = false, require = 1)
    private void tnl$renderStaffInHotbar(GuiGraphics graphics, LivingEntity holder, ItemStack stack,
                                        int x, int y, int seed, Operation<Void> original) {
        if (stack.getItem() instanceof ModularStaffItem) {
            var pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(x + 8, y + 8, 130);
                if (ModularStaffRenderer.renderPreview(stack, pose, graphics.bufferSource(), 15)) {
                    graphics.flush();
                    return;
                }
            } finally {
                pose.popPose();
            }
        }
        original.call(graphics, holder, stack, x, y, seed);
    }

    private static final String ITEM_ARGS = "(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;III)V";
}
