package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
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
    /** Half of the crescent's opening angle, in degrees. */
    private static final double SPAN = 76.0;
    private static final int SEGMENTS = 24;
    private static final int TRAIL_STEPS = 18;

    public DreadsteelSlashRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(DreadsteelSlashEntity entity) { return CORE; }

    @Override public void render(DreadsteelSlashEntity entity, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float fade = entity.isSwingSlash()
                ? Mth.clamp(1f - (entity.trailAge() + partial) / (float) DreadsteelSlashEntity.SWING_LIFETIME, 0f, 1f)
                : 1f;
        if (fade <= .02f) { super.render(entity, yaw, partial, pose, buffers, light); return; }

        Vec3 motion = entity.getDeltaMovement();
        Vec3 dir = motion.lengthSqr() < 1e-8 ? new Vec3(0, 0, 1) : motion.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 perpendicular = up.subtract(dir.scale(up.dot(dir)));
        if (perpendicular.lengthSqr() < 1e-6) perpendicular = new Vec3(1, 0, 0).subtract(dir.scale(dir.x));
        perpendicular = perpendicular.normalize();
        // Randomly rotate the crescent plane about the flight axis; the projectile stays on aim.
        double roll = Math.toRadians(entity.bladeAngle());
        Vec3 tiltedUp = perpendicular.scale(Math.cos(roll)).add(dir.cross(perpendicular).scale(Math.sin(roll))).normalize();
        Vec3 v = dir.cross(tiltedUp).normalize();

        float radius = 1.5f * Math.max(.7f, entity.trailWidth());
        Matrix4f matrix = pose.last().pose();
        VertexConsumer vertices = buffers.getBuffer(StarfallRenderTypes.ARROW_TRAIL);
        wake(vertices, matrix, dir, v, radius, fade);
        blade(vertices, matrix, dir, v, radius, fade);
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    private static void blade(VertexConsumer out, Matrix4f matrix, Vec3 u, Vec3 v, float radius, float fade) {
        for (int i = 0; i < SEGMENTS; i++) {
            float t0 = i / (float) SEGMENTS, t1 = (i + 1) / (float) SEGMENTS;
            float w0 = radius * (.025f + .30f * taper(t0));
            float w1 = radius * (.025f + .30f * taper(t1));
            Vec3 inner0 = arcPoint(u, v, radius, t0);
            Vec3 inner1 = arcPoint(u, v, radius, t1);
            Vec3 crest0 = inner0.add(u.scale(w0 * .78)), crest1 = inner1.add(u.scale(w1 * .78));
            Vec3 edge0 = inner0.add(u.scale(w0)), edge1 = inner1.add(u.scale(w1));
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

    private static Vec3 arcPoint(Vec3 forward, Vec3 across, float radius, float fraction) {
        double angle = Math.toRadians(SPAN) * (2.0 * fraction - 1);
        return forward.scale(radius * Math.cos(angle)).add(across.scale(radius * Math.sin(angle)));
    }

    private static void wake(VertexConsumer out, Matrix4f matrix, Vec3 forward, Vec3 across,
                             float radius, float fade) {
        Vec3[] arc = new Vec3[SEGMENTS + 1];
        float[] opacity = new float[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            float fraction = i / (float) SEGMENTS;
            arc[i] = arcPoint(forward, across, radius, fraction);
            opacity[i] = fade * (.48f + .42f * taper(fraction));
        }
        for (int row = 0; row < TRAIL_STEPS; row++) {
            float near = row / (float) TRAIL_STEPS, far = (row + 1) / (float) TRAIL_STEPS;
            Vec3 nearOffset = forward.scale(-3.4 * near), farOffset = forward.scale(-3.4 * far);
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

    private static int wakeColor(float progress) {
        return Mth.lerpInt(progress, 0xa1, 0x37) << 16
                | Mth.lerpInt(progress, 0x5e, 0x29) << 8
                | Mth.lerpInt(progress, 0xe8, 0x86);
    }

    private static float taper(float t) {
        return (float) Math.pow(Math.sin(Math.PI * Mth.clamp(t, 0f, 1f)), .55);
    }

}
