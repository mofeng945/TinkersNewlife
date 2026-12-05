package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.handler.StarwellIntro;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(SoundEngine.class)
abstract class StarwellIntroSoundMixin {
    @Shadow(aliases = "f_120226_", remap = false) @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;
    @Unique private float tnl$lastGain = 1F;

    @Inject(method = {"calculateVolume(FLnet/minecraft/sounds/SoundSource;)F",
            "m_235257_(FLnet/minecraft/sounds/SoundSource;)F"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void tnl$duckNewSounds(float volume, SoundSource source, CallbackInfoReturnable<Float> ci) {
        if (tnl$isAmbience(source)) ci.setReturnValue(ci.getReturnValueF() * StarwellIntro.ambientGain());
    }

    @Inject(method = {"tickNonPaused", "m_120326_"}, at = @At("HEAD"), remap = false)
    private void tnl$duckPlayingSounds(CallbackInfo ci) {
        float gain = StarwellIntro.ambientGain();
        if (gain == tnl$lastGain) return;
        tnl$lastGain = gain;
        var options = net.minecraft.client.Minecraft.getInstance().options;
        instanceToChannel.forEach((sound, handle) -> {
            SoundSource source = sound.getSource();
            if (!tnl$isAmbience(source)) return;
            float volume = net.minecraft.util.Mth.clamp(sound.getVolume() * options.getSoundSourceVolume(source), 0F, 1F);
            handle.execute(channel -> channel.setVolume(volume * gain));
        });
    }

    @Unique
    private static boolean tnl$isAmbience(SoundSource source) {
        return source == SoundSource.AMBIENT || source == SoundSource.WEATHER || source == SoundSource.MUSIC;
    }
}
