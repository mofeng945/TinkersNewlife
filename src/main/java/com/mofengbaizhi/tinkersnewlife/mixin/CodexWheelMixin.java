package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.CodexDisplay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay", remap = false)
abstract class CodexWheelMixin {
    @Shadow public boolean active;
    @Shadow public abstract void close();

    @Inject(method = "open", at = @At("RETURN"))
    private void tnl$open(CallbackInfo callback) {
        CodexDisplay.open();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void tnl$showBook(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height,
                              CallbackInfo callback) {
        if (!active) return;
        callback.cancel();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || minecraft.mouseHandler.isMouseGrabbed()
                || !CodexDisplay.renderBook(graphics, width, height)) close();
    }
}
