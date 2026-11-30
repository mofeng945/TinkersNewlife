package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Deque;

/** Procedural, render-only effects for the dragon staff's release and recall actions. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class DragonStaffActionEffects {
    private static final int SEGMENTS = 64;
    private static final int MAX_EFFECTS = 64;
    private static final double TAU = Math.PI * 2;
    private static final RenderType LIGHT = RenderType.create(
            "tinkersnewlife:dragon_staff_action", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 2048, false, false, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateAccess.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateAccess.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateAccess.NO_CULL)
                    .setWriteMaskState(RenderStateAccess.COLOR_WRITE)
                    .createCompositeState(false));
    private static final Deque<Effect> EFFECTS = new ArrayDeque<>();
    private static ClientLevel world;

    private record Effect(int action, Vec3 position, float radius, int duration, long startTick, int target) {}

    private DragonStaffActionEffects() {}

    /** Called on the client main thread; the position is at ground/feet level and duration is in ticks. */
    public static void play(int action, Vec3 position, float radius, int duration, int target) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || (action < 0 || action > 2) || position == null
                || !Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)
                || !Float.isFinite(radius) || radius <= 0 || duration <= 0) return;
        if (world != level) {
            EFFECTS.clear();
            world = level;
        }
        if (EFFECTS.size() >= MAX_EFFECTS) EFFECTS.removeFirst();
        EFFECTS.addLast(new Effect(action, position, radius, duration, level.getGameTime() + (action == 0 ? 5 : 0), target));
    }

    public static float recallScale(net.minecraft.world.entity.LivingEntity entity, float partialTick) {
        if (entity.level() != world) return 1f;
        var newestFirst = EFFECTS.descendingIterator();
        while (newestFirst.hasNext()) {
            Effect effect = newestFirst.next();
            if (effect.action() == 0 || effect.target() != entity.getId()) continue;
            float progress = (world.getGameTime() - effect.startTick() + partialTick) / effect.duration();
            if (progress >= 1) continue;
            if (effect.action() == 2) {
                return .02f + .98f * (float)ease(Mth.clamp((progress - .12f) / .68f, 0f, 1f));
            }
            return 1f - .98f * (float)ease(Mth.clamp((progress - .65f) / .35f, 0f, 1f));
        }
        return 1f;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (world == event.getLevel()) {
            EFFECTS.clear();
            world = null;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || EFFECTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (world == null || mc.level != world) {
            EFFECTS.clear();
            world = null;
            return;
        }
        long tick = world.getGameTime();
        EFFECTS.removeIf(effect -> tick - effect.startTick() >= effect.duration());
        Vec3 camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vertices = null;
        for (Effect effect : EFFECTS) {
            if (tick < effect.startTick()) continue;
            var target = effect.target() >= 0 ? world.getEntity(effect.target()) : null;
            Vec3 location = target == null ? effect.position() : target.getPosition(event.getPartialTick());
            double range = 96.0 + effect.radius();
            if (location.distanceToSqr(camera) > range * range) continue;
            float progress = Mth.clamp((tick - effect.startTick() + event.getPartialTick()) / effect.duration(), 0f, 1f);
            if (progress >= 1f) continue;
            if (vertices == null) vertices = buffers.getBuffer(LIGHT);
            poses.pushPose();
            try {
                Vec3 offset = location.subtract(camera);
                poses.translate(offset.x, offset.y + .06, offset.z);
                Matrix4f pose = poses.last().pose();
                if (effect.action() == 0) release(vertices, pose, effect.radius(), progress);
                else recall(vertices, pose, effect.radius(), progress);
            } finally {
                poses.popPose();
            }
        }
        if (vertices != null) buffers.endBatch(LIGHT);
    }

    private static void release(VertexConsumer v, Matrix4f m, double radius, float progress) {
        double remaining = 1 - progress;
        double front = radius * (1 - .92 * remaining * remaining);
        int alpha = (int) (240 * (1 - ease(Mth.clamp((progress - .12f) / .88f, 0f, 1f))));
        ring(v, m, front, front * .14, 0, 0xf2a855, alpha);
        ring(v, m, front * .77, front * .055, .015, 0xffda95, alpha * 2 / 3);
        ring(v, m, front * .46, front * .04, .024, 0xffe8bd, alpha / 2);
        for (int i = 0; i < 12; i++) {
            double a = i * TAU / 12 + progress * .35;
            stroke(v, m, front * .53, a, front * .70, a + .12, .034, front * .025, 0xffd48a, alpha);
            stroke(v, m, front * .70, a + .12, front * .53, a + .24, .034, front * .025, 0xffd48a, alpha);
        }
    }

    private static void recall(VertexConsumer v, Matrix4f m, double radius, float progress) {
        double fade = 1 - ease(Mth.clamp((progress - .30f) / .70f, 0f, 1f));
        double rise = ease(Math.min(1f, .25f + progress * 5));
        double size = radius * (.74 + .26 * rise);
        int alpha = (int) (210 * fade * (.45 + .55 * rise));
        ring(v, m, size * .94, size * .095, 0, 0x7ed8ff, alpha);
        ring(v, m, size * .79, size * .04, .016, 0xd5f9ff, alpha);
        ring(v, m, size * .39, size * .055, .024, 0x9c9bff, alpha);
        for (int i = 0; i < 6; i++) {
            double a = i * TAU / 6 - progress * .85;
            stroke(v, m, size * .72, a, size * .72, a + TAU / 3, .035, size * .014, 0xb3eaff, alpha * 3 / 4);
            double b = i * TAU / 6 + progress * .45;
            stroke(v, m, size * .88, b, size, b, .047, size * .018, 0xe3faff, alpha);
        }
        double height = radius * (1.4 + .9 * rise);
        for (int i = 0; i < SEGMENTS; i++) {
            double a = TAU * i / SEGMENTS, b = TAU * (i + 1) / SEGMENTS;
            int nearA = columnAlpha(a, progress, alpha), nearB = columnAlpha(b, progress, alpha);
            band(v, m, size * .96, .04, size * .89, height * .22, a, b, 0x8dceff, 0, 0, nearA, nearB);
            band(v, m, size * .89, height * .22, size * .68, height, a, b, 0x8dceff, nearA, nearB, 0, 0);
        }
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static int columnAlpha(double angle, float progress, int alpha) {
        return (int) (alpha * (.11 + .10 * (.5 + .5 * Math.cos(angle * 6 + progress * TAU))));
    }

    private static void ring(VertexConsumer v, Matrix4f m, double radius, double width, double y, int color, int alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a = TAU * i / SEGMENTS, b = TAU * (i + 1) / SEGMENTS;
            band(v, m, radius - width, y, radius, y, a, b, color, 0, 0, alpha, alpha);
            band(v, m, radius, y, radius + width, y, a, b, color, alpha, alpha, 0, 0);
        }
    }

    private static void band(VertexConsumer v, Matrix4f m, double r0, double y0, double r1, double y1,
                             double a, double b, int color, int a0, int b0, int a1, int b1) {
        double ax = Math.cos(a), az = Math.sin(a), bx = Math.cos(b), bz = Math.sin(b);
        vertex(v, m, r0 * ax, y0, r0 * az, color, a0);
        vertex(v, m, r0 * bx, y0, r0 * bz, color, b0);
        vertex(v, m, r1 * bx, y1, r1 * bz, color, b1);
        vertex(v, m, r1 * ax, y1, r1 * az, color, a1);
    }

    private static void stroke(VertexConsumer v, Matrix4f m, double r0, double a, double r1, double b,
                               double y, double width, int color, int alpha) {
        double x0 = r0 * Math.cos(a), z0 = r0 * Math.sin(a), x1 = r1 * Math.cos(b), z1 = r1 * Math.sin(b);
        double length = Math.hypot(x1 - x0, z1 - z0);
        if (length < .00001) return;
        double dx = (z1 - z0) * width / length, dz = (x0 - x1) * width / length;
        vertex(v, m, x0 + dx, y, z0 + dz, color, alpha);
        vertex(v, m, x1 + dx, y, z1 + dz, color, alpha);
        vertex(v, m, x1 - dx, y, z1 - dz, color, alpha);
        vertex(v, m, x0 - dx, y, z0 - dz, color, alpha);
    }

    private static void vertex(VertexConsumer v, Matrix4f m, double x, double y, double z, int color, int alpha) {
        v.vertex(m, (float) x, (float) y, (float) z).color(color >> 16, (color >> 8) & 255, color & 255, alpha).endVertex();
    }
}
