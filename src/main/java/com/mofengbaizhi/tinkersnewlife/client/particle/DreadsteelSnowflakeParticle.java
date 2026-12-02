package com.mofengbaizhi.tinkersnewlife.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class DreadsteelSnowflakeParticle extends TextureSheetParticle {
    private final float spin;

    public DreadsteelSnowflakeParticle(ClientLevel level, double x, double y, double z,
                                      double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        xd = vx;
        yd = vy;
        zd = vz;
        friction = .96f;
        gravity = 0;
        hasPhysics = false;
        lifetime = 17 + random.nextInt(9);
        quadSize = .10f + random.nextFloat() * .08f;
        roll = oRoll = random.nextFloat() * (float) (Math.PI * 2);
        spin = (random.nextFloat() - .5f) * .24f;
        setColor(.67f + random.nextFloat() * .23f, .30f + random.nextFloat() * .20f, 1);
        setSpriteFromAge(sprites);
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override public void tick() {
        super.tick();
        oRoll = roll;
        roll += spin;
        float remaining = Math.max(0, 1 - age / (float) lifetime);
        setAlpha(remaining * remaining);
    }

    @Override protected int getLightColor(float partialTick) {
        return 15728880;
    }
}
