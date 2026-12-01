package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.NlOptimizer;
import java.io.BufferedInputStream;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Read ahead on loose voice-pack files during Vorbis decoding. */
@Pseudo
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.client.sound.OggReader", remap = false)
abstract class MaidOggInputMixin {
    @ModifyArg(method = "readSoundDataFromFile", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/audio/OggAudioStream;<init>(Ljava/io/InputStream;)V"),
            index = 0, require = 0)
    private static InputStream nloptimizer$bufferLooseVorbis(InputStream input) {
        return NlOptimizer.bufferMaidVoiceFiles() ? new BufferedInputStream(input, 64 * 1024) : input;
    }
}
