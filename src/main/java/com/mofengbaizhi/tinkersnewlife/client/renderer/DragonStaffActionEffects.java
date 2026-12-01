package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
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

/** Procedural world-space effects for dragon staff actions and hits. */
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

    private record Effect(int action, Vec3 position, float radius, int duration, long startTick, int target, float yaw) {}

    private DragonStaffActionEffects() {}

    /** The position is at feet level for the circles and at the impact center for a bite. */
    public static void play(int action, Vec3 position, float radius, int duration, int target, int caster) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || action < DragonStaffAction.STOMP || action > DragonStaffAction.PRISMATIC_RELEASE || position == null
                || !Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)
                || !Float.isFinite(radius) || radius <= 0 || duration <= 0) return;
        if (world != level) {
            EFFECTS.clear();
            world = level;
        }
        if (EFFECTS.size() >= MAX_EFFECTS) EFFECTS.removeFirst();
        float yaw = 0;
        if (action == DragonStaffAction.BITE) {
            var attacker = level.getEntity(caster);
            Vec3 origin = attacker != null ? attacker.position() : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double dx = position.x - origin.x;
            double dz = position.z - origin.z;
            yaw = dx * dx + dz * dz > .001 ? (float) Math.atan2(-dx, -dz) : 0;
        }
        int delay = action == DragonStaffAction.STOMP ? 5 : 0;
        EFFECTS.addLast(new Effect(action, position, radius, duration, level.getGameTime() + delay, target, yaw));
    }

    public static float recallScale(net.minecraft.world.entity.LivingEntity entity, float partialTick) {
        if (entity.level() != world) return 1f;
        var newestFirst = EFFECTS.descendingIterator();
        while (newestFirst.hasNext()) {
            Effect effect = newestFirst.next();
            boolean release = DragonStaffAction.isRelease(effect.action());
            if ((!release && !DragonStaffAction.isRecall(effect.action())) || effect.target() != entity.getId()) continue;
            float progress = (world.getGameTime() - effect.startTick() + partialTick) / effect.duration();
            if (progress >= 1) continue;
            if (release) {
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
            boolean bite = effect.action() == DragonStaffAction.BITE;
            Vec3 location = effect.position();
            if (target != null) {
                location = target.getPosition(event.getPartialTick());
                if (bite) location = location.add(0, target.getBbHeight() * .5, 0);
            }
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
                if (bite) {
                    poses.mulPose(Axis.YP.rotation(effect.yaw()));
                    bite(vertices, poses.last().pose(), effect.radius(), progress);
                } else if (effect.action() == DragonStaffAction.STOMP) {
                    release(vertices, pose, effect.radius(), progress);
                } else {
                    // Preserve the established spell circle and scale animation for both transitions.
                    recall(vertices, pose, effect.radius(), progress);
                    if (effect.action() == DragonStaffAction.PRISMATIC_RECALL || effect.action() == DragonStaffAction.PRISMATIC_RELEASE) {
                        prismatic(vertices, pose, effect.radius(), progress, DragonStaffAction.isRelease(effect.action()));
                    }
                }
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

    private static void bite(VertexConsumer v, Matrix4f m, double radius, float progress) {
        double fade = 1 - ease(Mth.clamp((progress - .46) / .54, 0, 1));
        int alpha = (int) (240 * fade);
        double close = ease(Mth.clamp((progress - .08) / .36, 0, 1));
        double angle = .79 - .76 * close;
        jaw(v, m, radius, 1, angle, alpha);
        jaw(v, m, radius, -1, angle * .77, alpha);

        // A small burst on contact marks the instant the two rows of teeth meet.
        double flash = Mth.clamp((progress - .35) / .30, 0, 1);
        int flashAlpha = (int) (240 * Math.sin(Math.PI * flash));
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8;
            var direction = new Vec3(Math.cos(a), Math.sin(a), .14 * (i % 2 == 0 ? 1 : -1));
            var center = new Vec3(0, 0, radius * .30);
            beam(v, m, center.add(direction.scale(radius * (.22 + flash * .52))),
                    center.add(direction.scale(radius * (.42 + flash * .65))), radius * .026, 0xffefd0, flashAlpha);
        }
    }

    private static void jaw(VertexConsumer v, Matrix4f m, double radius, int side, double angle, int alpha) {
        int edge = side > 0 ? 0xffa33b : 0xff7d45;
        for (int cheek : new int[]{-1, 1}) {
            Vec3 hinge = jawPoint(radius, side, angle, cheek * .49, 0, 0);
            Vec3 cheekbone = jawPoint(radius, side, angle, cheek * .67, .09, .45);
            Vec3 muzzle = jawPoint(radius, side, angle, cheek * .48, 0, 1.77);
            Vec3 nose = jawPoint(radius, side, angle, cheek * .27, 0, 2.02);
            beam(v, m, hinge, cheekbone, radius * .047, edge, alpha);
            beam(v, m, cheekbone, muzzle, radius * .047, edge, alpha);
            beam(v, m, muzzle, nose, radius * .040, edge, alpha);
            beam(v, m, nose, jawPoint(radius, side, angle, 0, 0, 2.04), radius * .040, edge, alpha);
            for (int tooth = 0; tooth < 4; tooth++) {
                double z = .65 + tooth * .30;
                double x = cheek * (.64 - tooth * .046);
                Vec3 root = jawPoint(radius, side, angle, x, 0, z);
                Vec3 back = jawPoint(radius, side, angle, x + cheek * .026, 0, z + .15);
                Vec3 tip = jawPoint(radius, side, angle, x * .90, tooth == 3 ? -.32 : -.20, z + .11);
                vertex(v, m, root.x, root.y, root.z, edge, alpha);
                vertex(v, m, back.x, back.y, back.z, edge, alpha);
                vertex(v, m, tip.x, tip.y, tip.z, 0xffefd0, alpha);
                vertex(v, m, tip.x, tip.y, tip.z, 0xffefd0, alpha);
            }
            if (side > 0) {
                Vec3 brow = jawPoint(radius, side, angle, cheek * .63, .29, .46);
                Vec3 horn = jawPoint(radius, side, angle, cheek * .79, .59, -.16);
                beam(v, m, cheekbone, brow, radius * .036, edge, alpha);
                beam(v, m, brow, horn, radius * .033, edge, alpha);
                beam(v, m, brow, jawPoint(radius, side, angle, cheek * .59, .13, .84), radius * .042, 0xffefd0, alpha);
            }
        }
    }

    private static Vec3 jawPoint(double radius, int side, double angle, double x, double y, double z) {
        double sin = Math.sin(angle), cos = Math.cos(angle);
        return new Vec3(x * radius, side * (y * cos + z * sin + .03) * radius, (z * cos - y * sin - .89) * radius);
    }

    private static final int[] PRISM_COLORS = {0xff8657, 0xffd16b, 0x9bfba5, 0x62e7ff, 0x949dff, 0xf497ff};

    private static void prismatic(VertexConsumer v, Matrix4f m, double radius, float progress, boolean release) {
        double motion = ease(progress);
        double fade = Math.sin(Math.PI * progress);
        for (int i = 0; i < PRISM_COLORS.length; i++) {
            double phase = TAU * i / PRISM_COLORS.length;
            int color = PRISM_COLORS[i];
            for (int j = 0; j < 12; j++) {
                double from = j / 12.0, to = (j + 1) / 12.0;
                Vec3 a = prismPoint(radius, phase, motion, from, release);
                Vec3 b = prismPoint(radius, phase, motion, to, release);
                int alpha = (int) (190 * fade * (.22 + .78 * to));
                beam(v, m, a, b, radius * (.009 + .015 * to), color, alpha);
            }
            Vec3 head = prismPoint(radius, phase, motion, 1, release);
            double size = radius * .065;
            beam(v, m, head.add(0, -size, 0), head.add(0, size, 0), size * .28, 0xfff9ef, (int) (235 * fade));
        }
    }

    private static Vec3 prismPoint(double radius, double phase, double progress, double tail, boolean release) {
        double time = Mth.clamp(progress - (1 - tail) * .34, 0, 1);
        double angle = phase + (release ? 1 : -1) * (time * TAU * 1.25 + tail * .40);
        double distance = radius * (release ? .22 + time * .96 : 1.10 - time * .84);
        double height = radius * (release ? .16 + time * 1.65 : .20 + time * 1.95);
        return new Vec3(distance * Math.cos(angle), height, distance * Math.sin(angle));
    }

    /** Crossed strips remain legible from overhead and at eye level. */
    private static void beam(VertexConsumer v, Matrix4f m, Vec3 a, Vec3 b, double width, int color, int alpha) {
        Vec3 axis = b.subtract(a).normalize();
        if (alpha <= 0 || axis.lengthSqr() < .0001) return;
        Vec3 reference = Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = axis.cross(reference).normalize().scale(width);
        strip(v, m, a, b, side, color, alpha);
        strip(v, m, a, b, axis.cross(side), color, alpha);
    }

    private static void strip(VertexConsumer v, Matrix4f m, Vec3 a, Vec3 b, Vec3 side, int color, int alpha) {
        vertex(v, m, a.x + side.x, a.y + side.y, a.z + side.z, color, alpha);
        vertex(v, m, b.x + side.x, b.y + side.y, b.z + side.z, color, alpha);
        vertex(v, m, b.x - side.x, b.y - side.y, b.z - side.z, color, alpha);
        vertex(v, m, a.x - side.x, a.y - side.y, a.z - side.z, color, alpha);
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
