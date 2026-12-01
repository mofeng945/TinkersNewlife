package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.NlOptimizer;
import java.io.IOException;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nododiiiii.ponderer.ponder.PonderPackInfo", remap = false)
abstract class PonderZipMixin {
    @Inject(method = "fromZip(Ljava/nio/file/Path;)Lcom/nododiiiii/ponderer/ponder/PonderPackInfo;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void nloptimizer$skipUnrelatedArchives(Path path, CallbackInfoReturnable<Object> callback) {
        if (!NlOptimizer.fastPonderZipLookup()) return;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            if (zip.getEntry("pack.json") == null) callback.setReturnValue(null);
        } catch (IOException | UnsupportedOperationException ignored) {
            // Let Ponderer handle invalid or nonstandard archives as before.
        }
    }
}
