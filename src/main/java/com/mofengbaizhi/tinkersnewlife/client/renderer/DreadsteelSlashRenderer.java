package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * One flying crescent plus a starry wake behind it. The crescent plane is built in world
 * space and tilted toward the flight axis, so it stays visible instead of collapsing edge-on.
 */
public final class DreadsteelSlashRenderer extends EntityRenderer<DreadsteelSlashEntity> {
    private static final ResourceLocation CORE =
            new ResourceLocation(TinkersNewlife.MOD_ID, "textures/entity/soldier_slash.png");
    private static final ResourceLocation TRAIL =
            new ResourceLocation(TinkersNewlife.MOD_ID, "textures/entity/dreadsteel_oracle_aurora_trail.png");
    private static final RenderType BLADE_TYPE = RenderType.entityTranslucentEmissive(CORE);
    private static final RenderType WAKE_TYPE = RenderType.entityTranslucentEmissive(TRAIL);
    /** Half of the crescent's opening angle, in degrees. */
    private static final double SPAN = 76.0;
    /** Keeps the crescent from turning into an invisible edge-on line. */
    private static final double TILT = 55.0;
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
        Vec3 u = dir.scale(Math.cos(Math.toRadians(TILT))).add(tiltedUp.scale(Math.sin(Math.toRadians(TILT)))).normalize();
        Vec3 v = dir.cross(u).normalize();

        float radius = 1.5f * Math.max(.7f, entity.trailWidth());
        Vec3 anchor = entity.getPosition(partial);

        pose.pushPose();
        try {
            pose.translate(anchor.x - entity.getX(), anchor.y - entity.getY(), anchor.z - entity.getZ());
            Matrix4f m = pose.last().pose();
            Minecraft.getInstance().getTextureManager().bindForSetup(CORE);
            VertexConsumer blade = buffers.getBuffer(BLADE_TYPE);
            // Layer a soft magenta halo, saturated body and white-hot inner edge.
            blade(blade, m, anchor, u, v, radius * 1.13f, fade * .30f);
            blade(blade, m, anchor, u, v, radius, fade);
            blade(blade, m, anchor, u, v, radius * .80f, fade * .72f);
            Minecraft.getInstance().getTextureManager().bindForSetup(TRAIL);
            wake(buffers.getBuffer(WAKE_TYPE), m, dir, u, v, radius, fade);
        } finally {
            pose.popPose();
        }
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    private static void blade(VertexConsumer out, Matrix4f m, Vec3 anchor, Vec3 u, Vec3 v,
                              float radius, float fade) {
        float half = (float) Math.toRadians(SPAN);
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = -half + 2 * half * i / SEGMENTS;
            double a1 = -half + 2 * half * (i + 1) / SEGMENTS;
            float t0 = i / (float) SEGMENTS, t1 = (i + 1) / (float) SEGMENTS;
            float taper0 = taper(t0), taper1 = taper(t1);
            // Thin at both tips, thickest in the middle, like a sword arc.
            float w0 = radius * (.06f + .34f * taper0), w1 = radius * (.06f + .34f * taper1);
            Vec3 inner0 = u.scale(Math.cos(a0) * radius).add(v.scale(Math.sin(a0) * radius));
            Vec3 inner1 = u.scale(Math.cos(a1) * radius).add(v.scale(Math.sin(a1) * radius));
            Vec3 edge0 = inner0.add(u.scale(w0)), edge1 = inner1.add(u.scale(w1));
            emit(out, m, edge0, anchor, 255, 255, 255, fade * .98f, t0, 1f);
            emit(out, m, edge1, anchor, 255, 255, 255, fade * .98f, t1, 1f);
            emit(out, m, inner1, anchor, 255, 90, 255, fade * .96f, t1, 0f);
            emit(out, m, inner0, anchor, 180, 24, 255, fade * .92f, t0, 0f);
        }
    }

    private static void wake(VertexConsumer out, Matrix4f m, Vec3 dir, Vec3 u, Vec3 v,
                             float radius, float fade) {
        // The wake is as wide as the crescent's chord and fades out behind it.
        float halfWidth = radius * (float) Math.sin(Math.toRadians(SPAN));
        float length = 3.4f;
        for (int i = 0; i < TRAIL_STEPS; i++) {
            float t0 = i / (float) TRAIL_STEPS, t1 = (i + 1) / (float) TRAIL_STEPS;
            float w0 = halfWidth * (1f - t0) * .92f, w1 = halfWidth * (1f - t1) * .92f;
            float a0 = fade * (1f - t0) * .90f, a1 = fade * (1f - t1) * .90f;
            Vec3 back0 = dir.scale(-length * t0), back1 = dir.scale(-length * t1);
            Vec3 l0 = back0.subtract(v.scale(w0)), r0 = back0.add(v.scale(w0));
            Vec3 l1 = back1.subtract(v.scale(w1)), r1 = back1.add(v.scale(w1));
            emit(out, m, l0, Vec3.ZERO, 255, 255, 255, a0, t0, 0f);
            emit(out, m, r0, Vec3.ZERO, 255, 255, 255, a0, t0, 1f);
            emit(out, m, r1, Vec3.ZERO, 255, 255, 255, a1, t1, 1f);
            emit(out, m, l1, Vec3.ZERO, 255, 255, 255, a1, t1, 0f);
            float coreW0 = w0 * .18f, coreW1 = w1 * .18f;
            emit(out, m, back0.subtract(v.scale(coreW0)), Vec3.ZERO, 255, 255, 255, a0 * .75f, t0, .42f);
            emit(out, m, back0.add(v.scale(coreW0)), Vec3.ZERO, 255, 255, 255, a0 * .75f, t0, .58f);
            emit(out, m, back1.add(v.scale(coreW1)), Vec3.ZERO, 255, 255, 255, a1 * .75f, t1, .58f);
            emit(out, m, back1.subtract(v.scale(coreW1)), Vec3.ZERO, 255, 255, 255, a1 * .75f, t1, .42f);
        }
    }

    private static float taper(float t) {
        return (float) Math.pow(Math.sin(Math.PI * Mth.clamp(t, 0f, 1f)), .55);
    }

    private static void emit(VertexConsumer out, Matrix4f m, Vec3 world, Vec3 anchor,
                             int r, int g, int b, float alpha, float u, float v) {
        out.vertex(m, (float)(world.x-anchor.x), (float)(world.y-anchor.y), (float)(world.z-anchor.z))
                .color(r, g, b, (int)(Mth.clamp(alpha, 0f, 1f)*255))
                .uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880)
                .normal(0, 0, 1).endVertex();
    }
}
