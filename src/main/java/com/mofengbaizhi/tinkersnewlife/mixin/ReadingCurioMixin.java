package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.CodexInput;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.SlotContext;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.render.SpellBookCurioRenderer", remap = false)
abstract class ReadingCurioMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void tinkersnewlife$hideWornBook(ItemStack stack, SlotContext slot, PoseStack pose,
            RenderLayerParent<?, ?> parent, MultiBufferSource buffers, int light, float swing, float amount,
            float partial, float age, float yaw, float pitch, CallbackInfo callback) {
        if (slot.entity() != null && CodexInput.reading(slot.entity())) callback.cancel();
    }
}
