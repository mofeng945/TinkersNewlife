package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.LoadingWindow;
import java.util.function.BooleanSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.WorldOpenFlows", remap = false)
abstract class WorldOpenFlowsMixin {
    @ModifyArg(method = "m_246486_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;m_18701_(Ljava/util/function/BooleanSupplier;)V"), index = 0, require = 0)
    private BooleanSupplier nloptimizer$pollWhileWaitingProduction(BooleanSupplier finished) {
        return nloptimizer$pollWhileWaiting(finished);
    }

    @ModifyArg(method = "loadWorldDataBlocking", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;managedBlock(Ljava/util/function/BooleanSupplier;)V"), index = 0, require = 0)
    private BooleanSupplier nloptimizer$pollWhileWaiting(BooleanSupplier finished) {
        return () -> {
            LoadingWindow.poll();
            return finished.getAsBoolean();
        };
    }
}
