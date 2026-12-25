package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.starall_lib.api.client.PortalRenderer;
import com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class StarwellIntroEffects {
    private static final PortalRenderer GATE = new PortalRenderer(0xFFE2D8FF, 0xFF8549BA, 0xFF080900, 42);
    private static final double GATE_Z = -StarwellIntro.ENTRY_DISTANCE + .13;
    private static final double HAND_X = 0.93;
    private static final BlockParticleOption DEBRIS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState());

    private StarwellIntroEffects() {}

    static void gates(PoseStack pose, MultiBufferSource buffers, Vec3 origin, double age) {
        float central = envelope(age, StarwellIntro.GATE_OPEN, 10, StarwellIntro.STEP_END, 11);
        float right = handGate(age, StarwellIntro.RIGHT_DRAW);
        float left = handGate(age, StarwellIntro.LEFT_DRAW);
        if (central <= 0 && right <= 0 && left <= 0) return;
        VertexConsumer quads = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f matrix = pose.last().pose();
        if (central > 0) {
            GATE.draw(quads, matrix, origin.add(0, 0.97, GATE_Z), .68F * central, 1.03F * central,
                    age, 0, age < PacketStarwellIntro.REVEAL || origin.z + GATE_Z < 0, true);
        }
        if (right > 0) {
            GATE.draw(quads, matrix, origin.add(-HAND_X, 1.23, .04), .32F * right, .52F * right, age, 1.12, true, false);
        }
        if (left > 0) {
            GATE.draw(quads, matrix, origin.add(HAND_X, 1.23, .04), .32F * left, .52F * left, age, -1.12, true, false);
        }
    }

    private static float handGate(double age, int draw) {
        return envelope(age, draw - 13, 11, draw + 14, 9);
    }

    static void particles(ClientLevel level, Vec3 altar, int age, int lastAge) {
        if (lastAge >= 0 && lastAge < StarwellIntro.GATE_OPEN && age >= StarwellIntro.GATE_OPEN) {
            burst(level, altar.add(0, .97, GATE_Z), 22, .8);
        }
        int walking = age - PacketStarwellIntro.REVEAL;
        if (walking > 0 && age < StarwellIntro.STEP_END && walking % 8 == 0) {
            double z = StarwellIntro.entryDistance(age);
            burst(level, altar.add(walking % 16 == 0 ? .19 : -.19, .09, z), 5, .16);
        }
        if (lastAge >= 0 && lastAge < StarwellIntro.RIGHT_DRAW && age >= StarwellIntro.RIGHT_DRAW) {
            burst(level, altar.add(-HAND_X, 1.23, .04), 15, .36);
        }
        if (lastAge >= 0 && lastAge < StarwellIntro.LEFT_DRAW && age >= StarwellIntro.LEFT_DRAW) {
            burst(level, altar.add(HAND_X, 1.23, .04), 15, .36);
        }
    }

    private static void burst(ClientLevel level, Vec3 origin, int count, double spread) {
        var random = level.random;
        for (int i = 0; i < count; i++) {
            double x = (random.nextDouble() - .5) * 2;
            double y = (random.nextDouble() - .5) * 2;
            double z = (random.nextDouble() - .5) * 2;
            level.addParticle(i % 4 == 0 ? ParticleTypes.END_ROD : DEBRIS,
                    origin.x + x * spread, origin.y + y * spread, origin.z + z * spread * .3,
                    x * .15, .045 + y * .11, z * .16);
        }
    }

    static void impact(GuiGraphics gui, int width, int height, int bar, double age) {
        double since = age - (age < StarwellIntro.LEFT_DRAW ? StarwellIntro.RIGHT_DRAW : StarwellIntro.LEFT_DRAW);
        if (since < 0 || since >= 3) return;
        int tint = since < 1 ? 0x4DFFFFFF : ((int) (52 * (3 - since) / 2)) << 24;
        gui.fill(0, bar, width, height - bar, tint);
    }

    private static float envelope(double time, int open, int rise, int close, int fall) {
        return (float) (Mth.clamp((time - open) / rise, 0, 1) * Mth.clamp((close - time) / fall, 0, 1));
    }
}
