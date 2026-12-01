package com.mofengbaizhi.nloptimizer.mixin;

import com.mofengbaizhi.nloptimizer.NlOptimizer;
import com.mofengbaizhi.nloptimizer.ClientMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ParticleEngine.class, remap = false)
abstract class AmbientParticleMixin {
    @Inject(method = {"createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            "m_107370_(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;"},
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nloptimizer$skipDistantAmbient(ParticleOptions options, double x, double y, double z,
                                                  double dx, double dy, double dz, CallbackInfoReturnable<Particle> callback) {
        var type = options.getType();
        if (type != ParticleTypes.ASH && type != ParticleTypes.WHITE_ASH && type != ParticleTypes.CRIMSON_SPORE
                && type != ParticleTypes.WARPED_SPORE && type != ParticleTypes.MYCELIUM && type != ParticleTypes.UNDERWATER) return;
        int distance = NlOptimizer.ambientParticleDistance();
        if (distance == 0 || type.getOverrideLimiter()) return;
        var client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || client.level == null) return;
        var camera = client.gameRenderer.getMainCamera();
        if (camera.isInitialized() && camera.getPosition().distanceToSqr(x, y, z) > (double) distance * distance) {
            ClientMetrics.ambientParticleSkipped();
            callback.setReturnValue(null);
        }
    }
}
