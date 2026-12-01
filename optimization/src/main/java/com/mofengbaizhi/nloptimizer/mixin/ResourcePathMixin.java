package com.mofengbaizhi.nloptimizer.mixin;

import net.minecraft.FileUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FileUtil.class, remap = false)
abstract class ResourcePathMixin {
    @Inject(method = {"isValidStrictPathSegment(Ljava/lang/String;)Z", "m_245636_(Ljava/lang/String;)Z"},
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void nloptimizer$validateWithoutMatcher(String segment, CallbackInfoReturnable<Boolean> result) {
        // Preserve vanilla's exact [-._a-z0-9]+ grammar.
        for (int i = 0; i < segment.length(); i++) {
            char c = segment.charAt(i);
            if ((c < 'a' || c > 'z') && (c < '0' || c > '9') && c != '-' && c != '.' && c != '_') {
                result.setReturnValue(false);
                return;
            }
        }
        result.setReturnValue(!segment.isEmpty());
    }
}
