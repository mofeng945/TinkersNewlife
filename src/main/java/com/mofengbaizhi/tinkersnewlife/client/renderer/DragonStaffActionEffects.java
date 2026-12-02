package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
import com.mofengbaizhi.tinkersnewlife.client.handler.DragonStaffMaterialColors;
import com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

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
    private static final RenderType BITE_LIGHT = RenderType.create(
            "tinkersnewlife:dragon_staff_bite", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 2048, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateAccess.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateAccess.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateAccess.COLOR_WRITE)
                    .createCompositeState(false));
    private static final double HEXAGRAM_TIP_SCALE = .72;
    private static final double HEXAGRAM_NOTCH = 1 / Math.sqrt(3);
    private static final RenderType FLOOR_SKY = floorLayer("sky", "textures/environment/end_sky.png",
            RenderStateAccess.TRANSLUCENT_TRANSPARENCY);
    private static final RenderType FLOOR_STARS = floorLayer("stars", "textures/entity/end_portal.png",
            RenderStateAccess.LIGHTNING_TRANSPARENCY);
    private static final Deque<Effect> EFFECTS = new ArrayDeque<>();
    private static final Map<Integer, Vec3> WORLD_HEADS = new HashMap<>();
    private static HeadSample handHead;
    private static ClientLevel world;

    private record Effect(int action, Vec3 position, float radius, int duration, long startTick, int target, int caster, float yaw, int biteColor) {}
    private record HeadSample(int caster, Vec3 position) {}

    private DragonStaffActionEffects() {}

    /** The position is at feet level for the circles and at the impact center for a bite. */
    public static void play(int action, Vec3 position, float radius, int duration, int target, int caster) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || action < DragonStaffAction.STOMP || action > DragonStaffAction.PRISMATIC_RELEASE || position == null
                || !Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)
                || !Float.isFinite(radius) || radius <= 0 || duration <= 0) return;
        if (world != level) {
            EFFECTS.clear();
            WORLD_HEADS.clear();
            handHead = null;
            world = level;
        }
        if (EFFECTS.size() >= MAX_EFFECTS) EFFECTS.removeFirst();
        float yaw = 0;
        if (action == DragonStaffAction.BITE) {
            var attacker = level.getEntity(caster);
            Vec3 origin = attacker != null ? attacker.position() : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double dx = position.x - origin.x;
            double dz = position.z - origin.z;
            yaw = dx * dx + dz * dz > .001 ? (float) Math.atan2(dx, dz) : 0;
        }
        int delay = action == DragonStaffAction.STOMP ? 5 : 0;
        int biteColor = action == DragonStaffAction.BITE ? BITE_COLORS[level.random.nextInt(BITE_COLORS.length)] : 0;
        EFFECTS.addLast(new Effect(action, position, radius, duration, level.getGameTime() + delay, target, caster, yaw, biteColor));
    }

    /** Returns a normalized pulse for the caster's successful hits and dragon transitions. */
    public static float staffSurge(int casterId, float partialTick) {
        if (world == null || Minecraft.getInstance().level != world) return 0;
        long tick = world.getGameTime();
        float surge = 0;
        for (Effect effect : EFFECTS) {
            if (effect.caster() != casterId) continue;
            float age = tick - effect.startTick() + partialTick;
            if (age < 0 || age >= effect.duration()) continue;
            float progress = age / effect.duration();
            float pulse = switch (effect.action()) {
                case DragonStaffAction.BITE -> unitEase((progress + .09f) / .28f)
                        * (1 - unitEase((progress - .34f) / .60f));
                case DragonStaffAction.RECALL, DragonStaffAction.PRISMATIC_RECALL -> Math.max(
                        .75f * unitEase(progress / .13f) * (1 - unitEase((progress - .18f) / .35f)),
                        unitEase((progress - .58f) / .29f) * (1 - unitEase((progress - .90f) / .10f)));
                case DragonStaffAction.RELEASE, DragonStaffAction.PRISMATIC_RELEASE ->
                        unitEase(progress / .12f) * (1 - unitEase((progress - .22f) / .48f));
                default -> 0;
            };
            surge = Math.max(surge, pulse);
        }
        return surge;
    }

    private static float unitEase(float t) {
        return (float) ease(Mth.clamp(t, 0, 1));
    }

    // These final item poses already contain ItemRenderer's model-centering translation.
    static void captureWorldHead(int casterId, Matrix4f itemPose) {
        if (hasTransition(casterId)) WORLD_HEADS.put(casterId, posedHead(itemPose));
    }

    static void captureHandHead(int casterId, Matrix4f itemPose) {
        if (hasTransition(casterId)) handHead = new HeadSample(casterId, posedHead(itemPose));
    }

    private static boolean hasTransition(int casterId) {
        for (Effect effect : EFFECTS) {
            if (effect.caster() == casterId && isPrismatic(effect.action())) return true;
        }
        return false;
    }

    private static boolean isPrismatic(int action) {
        return action == DragonStaffAction.PRISMATIC_RECALL || action == DragonStaffAction.PRISMATIC_RELEASE;
    }

    private static Vec3 posedHead(Matrix4f itemPose) {
        var head = itemPose.transformPosition(new Vector3f(6.85f / 16, 26.4f / 16, .5f));
        return new Vec3(head.x, head.y, head.z);
    }

    public static float recallScale(LivingEntity entity, float partialTick) {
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
            WORLD_HEADS.clear();
            handHead = null;
            world = null;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (world == null || mc.level != world) {
            EFFECTS.clear();
            WORLD_HEADS.clear();
            handHead = null;
            world = null;
            return;
        }
        long tick = world.getGameTime();
        EFFECTS.removeIf(effect -> tick - effect.startTick() >= effect.duration());
        if (EFFECTS.isEmpty()) {
            WORLD_HEADS.clear();
            handHead = null;
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        Matrix4f viewToWorld = WORLD_HEADS.isEmpty() && handHead == null ? null : new Matrix4f(poses.last().pose()).invert();
        var buffers = mc.renderBuffers().bufferSource();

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
            poses.pushPose();
            try {
                Vec3 offset = location.subtract(camera);
                poses.translate(offset.x, offset.y + .06, offset.z);
                Matrix4f pose = poses.last().pose();
                if (bite) {
                    poses.mulPose(Axis.YP.rotation(effect.yaw()));
                    bite(buffers.getBuffer(BITE_LIGHT), poses, effect.radius(), progress, effect.biteColor());
                } else if (effect.action() == DragonStaffAction.STOMP) {
                    release(buffers.getBuffer(LIGHT), pose, effect.radius(), progress);
                } else {
                    RecallCircle circle = RecallCircle.at(effect.radius(), progress);
                    drawStarFloor(buffers, pose, circle.size() * HEXAGRAM_TIP_SCALE, circle.angle(), 0, circle.alpha(), progress);
                    VertexConsumer vertices = buffers.getBuffer(LIGHT);
                    recall(vertices, pose, effect.radius(), progress, circle);
                    if (isPrismatic(effect.action())) {
                        boolean release = DragonStaffAction.isRelease(effect.action());
                        prismatic(vertices, pose, effect.radius(), progress, release);
                        Vec3 head = staffHead(effect.caster(), event.getPartialTick(), camera, viewToWorld);
                        if (head != null) {
                            travelingLight(vertices, pose, head.subtract(location.add(0, .06, 0)),
                                    effect.radius(), progress, release);
                        }
                    }
                }
            } finally {
                poses.popPose();
            }
        }
        // World and first-person hands both supply a fresh sample each render frame.
        WORLD_HEADS.clear();
        handHead = null;
        buffers.endBatch(LIGHT);
        buffers.endBatch(BITE_LIGHT);
    }

    private static Vec3 staffHead(int casterId, float partialTick, Vec3 camera, Matrix4f viewToWorld) {
        if (!(world.getEntity(casterId) instanceof LivingEntity caster) || !DragonStaffAnimation.holdingStaff(caster)) return null;
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = mc.getCameraEntity() == caster && mc.options.getCameraType().isFirstPerson();
        Vec3 sampled = firstPerson && handHead != null && handHead.caster() == casterId
                ? handHead.position() : WORLD_HEADS.get(casterId);
        if (sampled != null && viewToWorld != null) {
            var relative = viewToWorld.transformPosition(new Vector3f((float) sampled.x, (float) sampled.y, (float) sampled.z));
            return camera.add(relative.x, relative.y, relative.z);
        }
        // First-person hands draw after the world pass, so an action's first frame may have no sample.
        Vec3 forward = caster.getViewVector(partialTick);
        Vec3 horizontal = new Vec3(forward.x, 0, forward.z).normalize();
        Vec3 right = new Vec3(-horizontal.z, 0, horizontal.x);
        double side = caster.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 eye = firstPerson ? camera : caster.getEyePosition(partialTick);
        return eye.add(forward.scale(firstPerson ? .86 : .57)).add(right.scale(side * (firstPerson ? .21 : .42)))
                .add(0, firstPerson ? -.05 : .09, 0);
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

    private static RenderType floorLayer(String name, String texture, RenderStateShard.TransparencyStateShard transparency) {
        return RenderType.create("tinkersnewlife:dragon_staff_floor_" + name, DefaultVertexFormat.POSITION_COLOR_TEX,
                VertexFormat.Mode.TRIANGLES, 512, false, false, RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorTexShader))
                        .setTextureState(new RenderStateShard.TextureStateShard(new ResourceLocation("minecraft", texture), true, false))
                        .setTransparencyState(transparency)
                        .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST)
                        .setCullState(RenderStateAccess.NO_CULL)
                        .setWriteMaskState(RenderStateAccess.COLOR_WRITE)
                        .createCompositeState(false));
    }

    private record RecallCircle(double size, double rise, double angle, int alpha) {
        static RecallCircle at(double radius, float progress) {
            double fade = 1 - ease(Mth.clamp((progress - .30f) / .70f, 0f, 1f));
            double rise = ease(Math.min(1f, .25f + progress * 5));
            return new RecallCircle(radius * (.74 + .26 * rise), rise, -progress * .85,
                    (int) (210 * fade * (.45 + .55 * rise)));
        }
    }

    static void drawStarFloor(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers, Matrix4f pose,
                              double radius, double rotation, double y, int alpha, double progress) {
        if (radius <= 0 || alpha <= 0) return;
        starFloor(buffers.getBuffer(FLOOR_SKY), pose, radius, rotation, y, 0x9ca6fb, alpha, .04 + progress * .045);
        buffers.endBatch(FLOOR_SKY);
        starFloor(buffers.getBuffer(FLOOR_STARS), pose, radius, rotation, y + .002, 0xafbfff, alpha, -.08 + progress * .085);
        buffers.endBatch(FLOOR_STARS);
    }

    private static void starFloor(VertexConsumer vertices, Matrix4f pose, double radius, double rotation,
                                  double y, int tint, int alpha, double drift) {
        // Alternate the triangle tips and edge intersections. A single fan fills their union
        // exactly once, so the center has the same opacity and UVs as the tips.
        for (int i = 0; i < 12; i++) {
            double angle = i * TAU / 12;
            double nextAngle = (i + 1) * TAU / 12;
            double length = i % 2 == 0 ? 1 : HEXAGRAM_NOTCH;
            double nextLength = i % 2 == 0 ? HEXAGRAM_NOTCH : 1;
            floorVertex(vertices, pose, radius, rotation, y, 0, 0, tint, alpha, drift);
            floorVertex(vertices, pose, radius, rotation, y, Math.cos(angle) * length,
                    Math.sin(angle) * length, tint, alpha, drift);
            floorVertex(vertices, pose, radius, rotation, y, Math.cos(nextAngle) * nextLength,
                    Math.sin(nextAngle) * nextLength, tint, alpha, drift);
        }
    }

    private static void floorVertex(VertexConsumer vertices, Matrix4f pose, double radius, double rotation, double y,
                                    double x, double z, int tint, int alpha, double drift) {
        double cos = Math.cos(rotation), sin = Math.sin(rotation);
        vertices.vertex(pose, (float) (radius * (x * cos - z * sin)), (float) y, (float) (radius * (x * sin + z * cos)))
                .color(tint >> 16, tint >> 8 & 255, tint & 255, alpha)
                .uv((float) (.5 + x * .40 + drift), (float) (.5 + z * .40 - drift * .6)).endVertex();
    }

    private static void recall(VertexConsumer v, Matrix4f m, double radius, float progress, RecallCircle circle) {
        double size = circle.size();
        int alpha = circle.alpha();
        ring(v, m, size * .94, size * .095, 0, 0x7ed8ff, alpha);
        ring(v, m, size * .79, size * .04, .016, 0xd5f9ff, alpha);
        ring(v, m, size * .39, size * .055, .024, 0x9c9bff, alpha);
        for (int i = 0; i < 6; i++) {
            double a = i * TAU / 6 + circle.angle();
            double tip = size * HEXAGRAM_TIP_SCALE;
            stroke(v, m, tip, a, tip, a + TAU / 3, .035, size * .014, 0xb3eaff, alpha * 3 / 4);
            double b = i * TAU / 6 + progress * .45;
            stroke(v, m, size * .88, b, size, b, .047, size * .018, 0xe3faff, alpha);
        }
        double height = radius * (1.4 + .9 * circle.rise());
        for (int i = 0; i < SEGMENTS; i++) {
            double a = TAU * i / SEGMENTS, b = TAU * (i + 1) / SEGMENTS;
            int nearA = columnAlpha(a, progress, alpha), nearB = columnAlpha(b, progress, alpha);
            band(v, m, size * .96, .04, size * .89, height * .22, a, b, 0x8dceff, 0, 0, nearA, nearB);
            band(v, m, size * .89, height * .22, size * .68, height, a, b, 0x8dceff, nearA, nearB, 0, 0);
        }
    }

    private static void bite(VertexConsumer v, PoseStack poses, double radius, float progress, int tint) {
        double fade = 1 - ease(Mth.clamp((progress - .46) / .54, 0, 1));
        double rise = ease(Mth.clamp(progress / .43, 0, 1));
        int alpha = (int) (90 * fade * ease(Mth.clamp(progress / .14, 0, 1)));
        double close = ease(Mth.clamp((progress - .36) / .27, 0, 1));
        Matrix4f m = poses.last().pose();
        var model = Minecraft.getInstance().getModelManager().getModel(DragonStaffMaterialColors.STUDY_MODEL);
        var parts = DragonStaffMaterialColors.skullParts(model);
        if (parts != null) {
            poses.pushPose();
            try {
                poses.translate(0, -1.48 * radius * (1 - rise), radius * (-1.03 + .27 * rise));
                poses.mulPose(Axis.YP.rotationDegrees(90));
                float scale = (float) radius * 3.5f;
                poses.scale(scale, scale, scale);
                skullPart(v, poses, parts.skull(), -.46 * (1 - close), tint, alpha);
                skullPart(v, poses, parts.jaw(), 1.02 * (1 - close) - .12 * close, tint, alpha);
            } finally {
                poses.popPose();
            }
        }

        // A small burst on contact marks the instant the two rows of teeth meet.
        double flash = Mth.clamp((progress - .54) / .30, 0, 1);
        int flashAlpha = (int) (94 * Math.sin(Math.PI * flash));
        for (int i = 0; i < 8; i++) {
            double a = TAU * i / 8;
            var direction = new Vec3(Math.cos(a), Math.sin(a), .14 * (i % 2 == 0 ? 1 : -1));
            var center = new Vec3(0, 0, radius * .30);
            beam(v, m, center.add(direction.scale(radius * (.22 + flash * .52))),
                    center.add(direction.scale(radius * (.42 + flash * .65))), radius * .017, tint, flashAlpha);
        }
    }

    private static final int[] BITE_COLORS = {0xe85a6b, 0x608de8, 0xa568db};

    private static final RandomSource SKULL_QUADS = RandomSource.create(42);

    private static void skullPart(VertexConsumer vertices, PoseStack poses, BakedModel model, double angle, int tint, int alpha) {
        poses.pushPose();
        try {
            // The staff mesh points down -X. Rotate both sections around the modeled jaw hinge.
            poses.mulPose(Axis.ZP.rotation((float) angle));
            poses.translate(-8.55 / 16, -24.95 / 16, -.5);
            Matrix4f matrix = poses.last().pose();
            SKULL_QUADS.setSeed(42);
            for (var face : model.getQuads(null, null, SKULL_QUADS)) {
                double shade = switch (face.getDirection()) {
                    case UP, WEST -> 1.0;
                    case NORTH, SOUTH -> .85;
                    case DOWN, EAST -> .66;
                };
                int color = ((int) ((tint >> 16 & 255) * shade) << 16)
                        | ((int) ((tint >> 8 & 255) * shade) << 8) | (int) ((tint & 255) * shade);
                int[] data = face.getVertices();
                int stride = data.length / 4;
                for (int i = 0; i < data.length; i += stride) {
                    vertex(vertices, matrix, Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]),
                            Float.intBitsToFloat(data[i + 2]), color, alpha);
                }
            }
        } finally {
            poses.popPose();
        }
    }

    private static final int[] TRAVEL_COLORS = {0xff965f, 0x8eeaff, 0xc29aff};

    private static void travelingLight(VertexConsumer v, Matrix4f matrix, Vec3 head, double radius,
                                       float progress, boolean release) {
        double angle = Math.atan2(head.z, head.x);
        for (int i = 0; i < TRAVEL_COLORS.length; i++) {
            double bearing = angle + (i - (TRAVEL_COLORS.length - 1) * .5) * .36;
            Vec3 ringEdge = new Vec3(Math.cos(bearing) * radius * .83, .10, Math.sin(bearing) * radius * .83);
            int color = TRAVEL_COLORS[i];
            double delay = i * .044;
            double phase = i * TAU / TRAVEL_COLORS.length;
            travelPulse(v, matrix, head, ringEdge, (progress - .025 - delay) / .32, phase, color, 1);
            if (!release) {
                travelPulse(v, matrix, ringEdge, head, (progress - .61 - delay * .6) / .26, phase + 1.7, color, .85);
            }
        }
    }

    private static void travelPulse(VertexConsumer v, Matrix4f matrix, Vec3 from, Vec3 to, double progress,
                                    double phase, int color, double strength) {
        if (progress <= 0 || progress >= 1.28) return;
        Vec3 direction = to.subtract(from);
        double length = direction.length();
        if (length < .15) return;
        Vec3 side = direction.cross(new Vec3(0, 1, 0)).normalize();
        double arch = Mth.clamp(length * .15, .25, 3.0);
        double width = Mth.clamp(length * .009, .023, .055);
        double front = Mth.clamp(progress, 0, 1);
        double back = Mth.clamp(progress - .28, 0, 1);
        double fade = ease(Math.min(1, progress / .13)) * (1 - ease(Mth.clamp((progress - .91) / .37, 0, 1)));
        Vec3 previous = travelPoint(from, direction, side, arch, phase, back);
        for (int i = 1; i <= 12; i++) {
            double fraction = i / 12.0;
            double t = Mth.lerp(fraction, back, front);
            Vec3 next = travelPoint(from, direction, side, arch, phase, t);
            int alpha = (int) (190 * strength * fade * ease(fraction));
            beam(v, matrix, previous, next, width * (.40 + .60 * fraction), color, alpha);
            beam(v, matrix, previous, next, width * .27, 0xf3f9ff, alpha / 2);
            previous = next;
        }
        for (int i = 0; i < 5; i++) {
            double t = progress - .055 * i;
            if (t <= 0 || t >= 1) continue;
            double spread = Math.sin(Math.PI * t) * (.035 + i * .025);
            double spin = phase + t * TAU * 1.65 + i * 2.4;
            Vec3 mote = travelPoint(from, direction, side, arch, phase, t)
                    .add(side.scale(Math.cos(spin) * spread)).add(0, Math.sin(spin) * spread, 0);
            double size = width * (1.55 - .14 * i);
            int alpha = (int) ((235 - i * 26) * strength * fade);
            beam(v, matrix, mote.add(0, -size, 0), mote.add(0, size, 0), size * .36, i == 0 ? 0xfff8e6 : color, alpha);
        }
    }

    private static Vec3 travelPoint(Vec3 from, Vec3 direction, Vec3 side, double arch, double phase, double t) {
        double envelope = Math.sin(Math.PI * t);
        double drift = Math.sin(phase + t * TAU) * envelope * Math.min(.36, arch * .42);
        return from.add(direction.scale(t)).add(side.scale(drift)).add(0, arch * envelope, 0);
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
