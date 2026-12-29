package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.CodexDisplay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.overlays.SpellBarOverlay", remap = false)
abstract class CodexBarMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void tnl$showCards(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height,
                               CallbackInfo callback) {
        callback.cancel();
        CodexDisplay.renderCards(graphics, width, height);
    }
}
