package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.NlOptimizer;
import java.util.Collection;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skip tooltip token generation while leaving recipe registration on JEI's normal path. */
@Pseudo
@Mixin(targets = "mezz.jei.common.search.PrefixInfo", remap = false)
abstract class JeiPrefixMixin {
    @Shadow public abstract char getPrefix();

    @Inject(method = "getStrings(Ljava/lang/Object;)Ljava/util/Collection;", at = @At("HEAD"), cancellable = true)
    private void nloptimizer$skipTooltipTokens(Object element, CallbackInfoReturnable<Collection<String>> callback) {
        if (getPrefix() == '$' && NlOptimizer.skipTooltipIndex()) callback.setReturnValue(List.of());
    }
}
