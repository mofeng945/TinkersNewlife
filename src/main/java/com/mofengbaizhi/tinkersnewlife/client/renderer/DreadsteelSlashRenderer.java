package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelBlade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.StarfallRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;


/**
 * The crescent lies in the plane spanned by the flight and blade-width axes.
 */
public final class DreadsteelSlashRenderer extends EntityRenderer<DreadsteelSlashEntity> {
    private static final ResourceLocation CORE =
            new ResourceLocation(TinkersNewlife.MOD_ID, "textures/entity/soldier_slash.png");
    private static final int SEGMENTS = DreadsteelBlade.SEGMENTS;
    private static final int TRAIL_STEPS = 18;

    public DreadsteelSlashRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(DreadsteelSlashEntity entity) { return CORE; }

    @Override public void render(DreadsteelSlashEntity entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float fade = entity.isSwingSlash()
                ? Mth.clamp(1f - (entity.trailAge() + partial) / (float) DreadsteelSlashEntity.SWING_LIFETIME, 0f, 1f)
                : 1f;
        if (fade <= .02f) { super.render(entity, yaw, partial, pose, buffers, light); return; }

        var geometry = DreadsteelBlade.of(entity.getDeltaMovement(), entity.bladeAngle(), entity.trailWidth());
        Matrix4f matrix = pose.last().pose();
        VertexConsumer vertices = buffers.getBuffer(StarfallRenderTypes.ARROW_TRAIL);
        wake(vertices, matrix, geometry, fade);
        edgeTrails(vertices, matrix, geometry, fade);
        blade(vertices, matrix, geometry, fade);
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    private static void blade(VertexConsumer out, Matrix4f matrix, DreadsteelBlade geometry, float fade) {
        for (int i = 0; i < SEGMENTS; i++) {
            float t0 = i / (float) SEGMENTS, t1 = (i + 1) / (float) SEGMENTS;
            float w0 = geometry.thickness(t0);
            float w1 = geometry.thickness(t1);
            Vec3 inner0 = geometry.inner(t0);
            Vec3 inner1 = geometry.inner(t1);
            Vec3 crest0 = inner0.add(geometry.forward().scale(w0 * .78)), crest1 = inner1.add(geometry.forward().scale(w1 * .78));
            Vec3 edge0 = inner0.add(geometry.forward().scale(w0)), edge1 = inner1.add(geometry.forward().scale(w1));
            // A continuous emissive strip with a bright ridge, visible from both sides.
            bladeVertex(out, matrix, inner0, 0x8829df, fade * .28f);
            bladeVertex(out, matrix, inner1, 0x8829df, fade * .28f);
            bladeVertex(out, matrix, crest1, 0xe7baff, fade * .98f);
            bladeVertex(out, matrix, crest0, 0xe7baff, fade * .98f);
            bladeVertex(out, matrix, crest0, 0xe7baff, fade * .98f);
            bladeVertex(out, matrix, crest1, 0xe7baff, fade * .98f);
            bladeVertex(out, matrix, edge1, 0xc268fa, fade * .20f);
            bladeVertex(out, matrix, edge0, 0xc268fa, fade * .20f);
        }
    }

    private static void bladeVertex(VertexConsumer out, Matrix4f matrix, Vec3 position, int color, float alpha) {
        out.vertex(matrix, (float) position.x, (float) position.y, (float) position.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (alpha * 255)).endVertex();
    }

    private static void wake(VertexConsumer out, Matrix4f matrix, DreadsteelBlade geometry, float fade) {
        Vec3[] arc = new Vec3[SEGMENTS + 1];
        float[] opacity = new float[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            float fraction = i / (float) SEGMENTS;
            arc[i] = geometry.inner(fraction);
            opacity[i] = fade * (.48f + .42f * DreadsteelBlade.taper(fraction));
        }
        // The projectile travels along a straight axis. Roll changes the blade's width axis only.
        Vec3 wakeDirection = geometry.forward().scale(-3.4);
        for (int row = 0; row < TRAIL_STEPS; row++) {
            float near = row / (float) TRAIL_STEPS, far = (row + 1) / (float) TRAIL_STEPS;
            Vec3 nearOffset = wakeDirection.scale(near), farOffset = wakeDirection.scale(far);
            float nearFade = (1 - near) * (1 - near), farFade = (1 - far) * (1 - far);
            int nearColor = wakeColor(near), farColor = wakeColor(far);
            for (int i = 0; i < SEGMENTS; i++) {
                bladeVertex(out, matrix, arc[i].scale(1 - .58 * near).add(nearOffset), nearColor, opacity[i] * nearFade);
                bladeVertex(out, matrix, arc[i + 1].scale(1 - .58 * near).add(nearOffset), nearColor, opacity[i + 1] * nearFade);
                bladeVertex(out, matrix, arc[i + 1].scale(1 - .58 * far).add(farOffset), farColor, opacity[i + 1] * farFade);
                bladeVertex(out, matrix, arc[i].scale(1 - .58 * far).add(farOffset), farColor, opacity[i] * farFade);
            }
        }
    }

    private static void edgeTrails(VertexConsumer out, Matrix4f matrix, DreadsteelBlade geometry, float fade) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3 tip = geometry.inner(side < 0 ? 0 : 1);
            for (int i = 0; i < TRAIL_STEPS; i++) {
                float a = i / (float) TRAIL_STEPS, b = (i + 1) / (float) TRAIL_STEPS;
                Vec3 start = trailPoint(geometry, tip, a), end = trailPoint(geometry, tip, b);
                Vec3 startWidth = geometry.across().scale(geometry.radius() * .09 * Math.sin(Math.PI * a));
                Vec3 endWidth = geometry.across().scale(geometry.radius() * .09 * Math.sin(Math.PI * b));
                float startAlpha = fade * (1 - a) * (1 - a), endAlpha = fade * (1 - b) * (1 - b);
                bladeVertex(out, matrix, start.subtract(startWidth), 0x994be7, startAlpha * .25f);
                bladeVertex(out, matrix, end.subtract(endWidth), 0x994be7, endAlpha * .25f);
                bladeVertex(out, matrix, end, 0xe3abff, endAlpha);
                bladeVertex(out, matrix, start, 0xe3abff, startAlpha);
                bladeVertex(out, matrix, start, 0xe3abff, startAlpha);
                bladeVertex(out, matrix, end, 0xe3abff, endAlpha);
                bladeVertex(out, matrix, end.add(endWidth), 0x994be7, endAlpha * .25f);
                bladeVertex(out, matrix, start.add(startWidth), 0x994be7, startAlpha * .25f);
            }
        }
    }

    private static Vec3 trailPoint(DreadsteelBlade geometry, Vec3 tip, float progress) {
        return tip.scale(1 - .36 * progress * progress).subtract(geometry.forward().scale(6.8 * progress));
    }

    private static int wakeColor(float progress) {
        return Mth.lerpInt(progress, 0xa1, 0x37) << 16
                | Mth.lerpInt(progress, 0x5e, 0x29) << 8
                | Mth.lerpInt(progress, 0xe8, 0x86);
    }

}
