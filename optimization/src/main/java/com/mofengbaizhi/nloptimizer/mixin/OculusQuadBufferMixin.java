package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.OculusBufferStorage;
import com.mojang.blaze3d.vertex.BufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.FullScreenQuadRenderer", remap = false)
abstract class OculusQuadBufferMixin {
    @Inject(method = "<init>()V", at = @At("RETURN"), locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
    private void nloptimizer$releaseUploadedQuad(CallbackInfo callback, BufferBuilder builder) {
        // VertexBuffer.upload consumes the rendered view. The constructor then abandons its builder.
        if (builder instanceof OculusBufferStorage storage) storage.nloptimizer$releaseStorage();
    }
}
