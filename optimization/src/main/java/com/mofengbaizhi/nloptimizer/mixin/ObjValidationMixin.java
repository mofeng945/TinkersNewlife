package com.mofengbaizhi.nloptimizer.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fast acceptance of common OBJ lines. Other inputs retain upstream validation. */
@Pseudo
@Mixin(targets = "mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject", remap = false)
abstract class ObjValidationMixin {
    @Unique private static final boolean nloptimizer$disabled = Boolean.getBoolean("nloptimizer.disableObjFastPath");

    @Inject(method = "isValidFace_V_VT_VN_Line(Ljava/lang/String;)Z", at = @At("HEAD"), cancellable = true)
    private static void nloptimizer$fastFace(String line, CallbackInfoReturnable<Boolean> result) {
        if (!nloptimizer$disabled && nloptimizer$isCommonFace(line)) result.setReturnValue(true);
    }

    @Unique private static boolean nloptimizer$isCommonFace(String line) {
        if (line == null || line.isEmpty() || line.charAt(0) != 'f') return false;
        int end = line.length();
        int i = 1;
        int vertices = 0;
        while (vertices < 4 && i < end && line.charAt(i) == ' ') {
            i++;
            for (int part = 0; part < 3; part++) {
                int first = i;
                while (i < end && nloptimizer$isDigit(line.charAt(i))) i++;
                if (i == first) {
                    return vertices >= 3 && part == 0 && nloptimizer$onlySpaces(line, i);
                }
                if (part < 2 && (i == end || line.charAt(i++) != '/')) return false;
            }
            vertices++;
        }
        return vertices >= 3 && nloptimizer$onlySpaces(line, i);
    }

    @Unique private static boolean nloptimizer$isDigit(char c) { return c >= '0' && c <= '9'; }

    @Unique private static boolean nloptimizer$onlySpaces(String line, int from) {
        while (from < line.length() && line.charAt(from) == ' ') from++;
        return from == line.length();
    }
}
