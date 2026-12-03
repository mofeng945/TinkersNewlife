package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.content.modifier.DemonSwordModifier;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Brighter, wider skull-style light moving along the actual Qi Control sword's mesh edges. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class FlyingSwordEdgeFlow {
    private static final double HALF_WIDTH = .057 / 16;
    private static final double SURFACE_OFFSET = .045 / 16;
    private static final int PERIOD = 96;
    private static final RenderType SOUL_FIRE = RenderType.create("tinkersnewlife:flying_sword_soul_fire",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1024, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateAccess.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateAccess.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateAccess.NO_CULL)
                    .setWriteMaskState(RenderStateAccess.COLOR_WRITE)
                    .createCompositeState(false));
    private static final List<Overlay> HAND = new ArrayList<>();
    private static final List<Overlay> WORLD = new ArrayList<>();
    private static final Map<BakedModel, Mesh> MESHES = new IdentityHashMap<>();
    private static boolean previewRendering;

    private record Point(int x, int y, int z) {
        static Point from(int[] data, int offset) {
            return new Point(Math.round(Float.intBitsToFloat(data[offset]) * 16384),
                    Math.round(Float.intBitsToFloat(data[offset + 1]) * 16384),
                    Math.round(Float.intBitsToFloat(data[offset + 2]) * 16384));
        }

        Vec3 position() { return new Vec3(x / 16384.0, y / 16384.0, z / 16384.0); }
    }

    private record EdgeKey(Point first, Point second) {
        static EdgeKey of(Point a, Point b) {
            int order = Comparator.comparingInt(Point::x).thenComparingInt(Point::y)
                    .thenComparingInt(Point::z).compare(a, b);
            return order <= 0 ? new EdgeKey(a, b) : new EdgeKey(b, a);
        }
    }

    private record Edge(Vec3 from, Vec3 to, Vec3 normal, Vec3 width) {}
    private record Mesh(List<Edge> edges, double minimum, double span) {}
    private record Overlay(Mesh mesh, BakedModel model, Matrix4f pose, boolean edges, boolean runes,
                           boolean lightning, boolean soulFire) {}

    private FlyingSwordEdgeFlow() {}

    public static void renderGuardSparks(PoseStack pose, MultiBufferSource buffers, Vec3 towardCamera, double age) {
        double life = age / 6;
        if (life >= 1) return;
        Vec3 facing = towardCamera.normalize();
        if (facing.lengthSqr() < 1.0e-6) facing = new Vec3(0, 0, 1);
        Vec3 horizontal = facing.cross(new Vec3(0, 1, 0)).normalize();
        if (horizontal.lengthSqr() < 1.0e-6) horizontal = new Vec3(1, 0, 0);
        Vec3 vertical = horizontal.cross(facing);
        var matrix = pose.last().pose();
        var vertices = buffers.getBuffer(DragonStaffSouls.LIGHT);
        int alpha = (int) (250 * (1 - life));
        for (int ray = 0; ray < 12; ray++) {
            double angle = ray * Math.PI / 6 + .17 * Math.sin(ray * 4.3);
            Vec3 radial = horizontal.scale(Math.cos(angle)).add(vertical.scale(Math.sin(angle)));
            Vec3 tangent = facing.cross(radial);
            double speed = .33 + .48 * (.5 + .5 * Math.sin(ray * 7.1));
            double distance = speed * life;
            Vec3 from = radial.scale(distance);
            Vec3 tip = radial.scale(distance + speed * .33 * (1 - life));
            strip(vertices, matrix, from, tip, tangent.scale(.028 * (1 - life)), 0xFF8B25, alpha / 2, 0);
            strip(vertices, matrix, from, tip, tangent.scale(.009 * (1 - life)), 0xFFF2C2, alpha, 0);
        }
    }

    public static void clearModels() {
        MESHES.clear();
        HAND.clear();
        WORLD.clear();
        FlyingSwordRunes.clearModels();
    }

    /** Tooltip models use the held geometry while drawing their effects in the current GUI pass. */
    public static void renderPreview(Runnable draw) {
        boolean previous = previewRendering;
        previewRendering = true;
        try {
            draw.run();
        } finally {
            previewRendering = previous;
        }
    }

    public static void enqueue(ItemStack stack, ItemDisplayContext view, BakedModel model,
                               PoseStack pose, MultiBufferSource buffers) {
        if (!(stack.getItem() instanceof FlyingSwordItem)) return;
        var tool = ToolHelper.getToolStack(stack);
        boolean edges = ToolHelper.getActiveModifierLevel(tool, Modifiers.QI_CONTROL.getId()) > 0;
        boolean runes = ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_FOLLOW_HEART.getId()) > 0;
        boolean lightning = ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_SENTIENCE.getId()) > 0;
        boolean soulFire = DemonSwordModifier.hasSouls(stack);
        if (!edges && !runes && !lightning && !soulFire) return;
        if (Minecraft.getInstance().level == null && view != ItemDisplayContext.GUI && !previewRendering) return;
        var mesh = edges ? mesh(model) : null;
        var overlay = new Overlay(mesh, model, new Matrix4f(pose.last().pose()), edges, runes, lightning, soulFire);
        if (view == ItemDisplayContext.GUI || previewRendering) {
            render(overlay, buffers, time());
            return;
        }
        var queue = view.firstPerson() ? HAND : WORLD;
        if (queue.size() < 128) queue.add(overlay);
    }

    public static void flushHand() { flush(HAND); }

    @SubscribeEvent
    public static void afterWorld(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) flush(WORLD);
    }

    @SubscribeEvent
    public static void endFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) { HAND.clear(); WORLD.clear(); }
    }

    private static final class OverlayBuffers {
        static final MultiBufferSource.BufferSource INSTANCE = MultiBufferSource.immediate(new BufferBuilder(4096));
    }

    private static void flush(List<Overlay> queue) {
        if (queue.isEmpty()) return;
        var buffers = OverlayBuffers.INSTANCE;
        try {
            double time = time();
            for (var overlay : queue) render(overlay, buffers, time);
        } finally {
            queue.clear();
            buffers.endBatch();
        }
    }

    private static double time() {
        var client = Minecraft.getInstance();
        return client.level == null ? (net.minecraft.Util.getMillis() / 50.0) % PERIOD
                : client.level.getGameTime() % PERIOD + client.getFrameTime();
    }

    private static Mesh mesh(BakedModel model) {
        var cached = MESHES.get(model);
        if (cached != null) return cached;
        if (MESHES.size() >= 256) MESHES.clear();
        var boundaries = new LinkedHashMap<EdgeKey, EnumSet<Direction>>();
        var random = RandomSource.create(42);
        // Include culled faces as well as the unculled material-part quads.
        for (int side = 0; side <= Direction.values().length; side++) {
            Direction face = side == Direction.values().length ? null : Direction.values()[side];
            random.setSeed(42);
            for (var quad : model.getQuads(null, face, random)) {
                int[] data = quad.getVertices();
                int stride = data.length / 4;
                for (int corner = 0; corner < 4; corner++) {
                    var from = Point.from(data, corner * stride);
                    var to = Point.from(data, ((corner + 1) % 4) * stride);
                    if (!from.equals(to)) boundaries.computeIfAbsent(EdgeKey.of(from, to), key ->
                            EnumSet.noneOf(Direction.class)).add(quad.getDirection());
                }
            }
        }
        double centerZ = boundaries.keySet().stream().mapToDouble(key -> key.first().position().z).average().orElse(.5);
        var edges = new ArrayList<Edge>();
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = Double.NEGATIVE_INFINITY;
        for (var entry : boundaries.entrySet()) {
            var from = entry.getKey().first().position();
            var to = entry.getKey().second().position();
            var direction = to.subtract(from);
            var faces = entry.getValue();
            // Generated material sprites have long front quads and subdivided side quads.
            // The front/back boundary of a side quad supplies the true pixel silhouette.
            boolean spriteRim = faces.size() == 1 && faces.iterator().next().getAxis() != Direction.Axis.Z
                    && Math.abs(direction.z) < 1e-5 && direction.lengthSqr() > 1e-8;
            if (faces.size() < 2 && !spriteRim) continue;
            Vec3 normal = Vec3.ZERO;
            for (var face : faces) normal = normal.add(face.getStepX(), face.getStepY(), face.getStepZ());
            if (spriteRim) normal = normal.add(0, 0, from.z < centerZ ? -1 : 1);
            normal = normal.normalize();
            var width = direction.cross(normal).normalize();
            if (width.lengthSqr() < 1e-8) continue;
            edges.add(new Edge(from, to, normal.scale(SURFACE_OFFSET), width.scale(HALF_WIDTH)));
            minimum = Math.min(minimum, Math.min(from.x + from.y, to.x + to.y));
            maximum = Math.max(maximum, Math.max(from.x + from.y, to.x + to.y));
        }
        var result = new Mesh(List.copyOf(edges), minimum, Math.max(1e-5, maximum - minimum));
        MESHES.put(model, result);
        return result;
    }

    private static void render(Overlay overlay, MultiBufferSource buffers, double time) {
        if (overlay.soulFire()) {
            var fire = buffers.getBuffer(SOUL_FIRE);
            soulMist(overlay.pose(), fire, time);
            soulFire(overlay.pose(), fire, time);
        }
        if (overlay.runes()) FlyingSwordRunes.render(overlay.model(), overlay.pose(), buffers, time);
        if (overlay.lightning()) lightning(overlay.pose(), buffers.getBuffer(DragonStaffSouls.LIGHT), time);
        if (!overlay.edges()) return;
        double cycle = time / PERIOD;
        double phase = cycle * 3;
        double head = (phase - Math.floor(phase)) * 1.36 - .18;
        int color = brighten(DragonStaffSouls.flowColor(cycle, head), .42);
        var vertices = buffers.getBuffer(DragonStaffSouls.LIGHT);
        var mesh = overlay.mesh();
        for (var edge : mesh.edges()) {
            double fromPhase = (edge.from().x + edge.from().y - mesh.minimum()) / mesh.span();
            double toPhase = (edge.to().x + edge.to().y - mesh.minimum()) / mesh.span();
            if (head < Math.min(fromPhase, toPhase) - .18 || head > Math.max(fromPhase, toPhase) + .18) continue;
            int segments = Math.max(1, (int) Math.ceil(Math.abs(toPhase - fromPhase) * 32));
            for (int i = 0; i < segments; i++) {
                double t0 = i / (double) segments, t1 = (i + 1.0) / segments;
                int alpha0 = alpha(fromPhase + (toPhase - fromPhase) * t0 - head);
                int alpha1 = alpha(fromPhase + (toPhase - fromPhase) * t1 - head);
                if (alpha0 == 0 && alpha1 == 0) continue;
                Vec3 a = edge.from().lerp(edge.to(), t0).add(edge.normal());
                Vec3 b = edge.from().lerp(edge.to(), t1).add(edge.normal());
                strip(vertices, overlay.pose(), a, b, edge.width().scale(2.2), color, alpha0 / 4, alpha1 / 4);
                strip(vertices, overlay.pose(), a, b, edge.width(), color, alpha0, alpha1);
                strip(vertices, overlay.pose(), a, b, edge.width().scale(.45), 0xF2FFFF, alpha0, alpha1);
            }
        }
    }

    private static void soulMist(Matrix4f pose, VertexConsumer vertices, double time) {
        for (int puff = 0; puff < 8; puff++) {
            double phase = (time / 24 + puff * .618) % 1;
            double along = .16 + puff * .095;
            double angle = puff * 2.4 + phase * 2.1;
            double drift = .065 + phase * .24;
            Vec3 center = new Vec3(along + Math.cos(angle) * drift + phase * .12,
                    along - Math.cos(angle) * drift + phase * .12, .5 + Math.sin(angle) * drift);
            double radius = .09 + phase * .14;
            int alpha = (int) (135 * Math.sin(Math.PI * phase) * (1 - phase * .4));
            Vec3 vertical = new Vec3(radius * .80, radius * .80, 0);
            mistFan(vertices, pose, center, new Vec3(radius, -radius, 0), vertical, alpha);
            mistFan(vertices, pose, center, new Vec3(0, 0, radius * 1.4), vertical, alpha);
        }
    }

    private static void mistFan(VertexConsumer vertices, Matrix4f pose, Vec3 center,
                                Vec3 horizontal, Vec3 vertical, int alpha) {
        Vec3 previous = center.add(horizontal);
        for (int side = 1; side <= 8; side++) {
            double angle = side * Math.PI / 4;
            Vec3 next = center.add(horizontal.scale(Math.cos(angle))).add(vertical.scale(Math.sin(angle)));
            vertex(vertices, pose, center, 0x705B81, alpha);
            vertex(vertices, pose, previous, 0x392842, 0);
            vertex(vertices, pose, next, 0x392842, 0);
            vertex(vertices, pose, next, 0x392842, 0);
            previous = next;
        }
    }

    private static void soulFire(Matrix4f pose, VertexConsumer vertices, double time) {
        for (int tongue = 0; tongue < 12; tongue++) {
            double phase = (time / 12 + tongue * .618) % 1;
            double along = .13 + (tongue % 6) * .133;
            double angle = tongue * 2.4 + time * Math.PI / 24;
            double direction = Math.cos(angle);
            double depth = Math.sin(angle);
            Vec3 root = new Vec3(along + direction * .08, along - direction * .08, .5 + depth * .08);
            Vec3 across = new Vec3(direction, -direction, depth).normalize();
            Vec3 lean = across.scale(.11 + phase * .14).add(.13, .13, 0);
            double width = .065 * (1 - phase * .65);
            int alpha = (int) (205 * Math.sin(Math.PI * phase));
            for (int segment = 0; segment < 4; segment++) {
                double a = segment / 4.0;
                double b = (segment + 1) / 4.0;
                Vec3 start = root.add(lean.scale(a)).add(across.scale(.035 * Math.sin(a * 6 - phase * 6) * a));
                Vec3 end = root.add(lean.scale(b)).add(across.scale(.035 * Math.sin(b * 6 - phase * 6) * b));
                Vec3 cross = lean.cross(across).normalize().scale(width);
                flameQuad(vertices, pose, start, end, cross.scale(1 - a), cross.scale(1 - b), 0x40214F, alpha, a, b);
                flameQuad(vertices, pose, start, end, cross.scale(.64 * (1 - a)), cross.scale(.64 * (1 - b)),
                        0x0B0710, alpha, a, b);
            }
        }
    }

    private static void flameQuad(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end,
                                  Vec3 fromWidth, Vec3 toWidth, int color, int alpha, double a, double b) {
        int fromAlpha = (int) (alpha * (1 - a));
        int toAlpha = (int) (alpha * (1 - b));
        vertex(vertices, pose, start.subtract(fromWidth), color, fromAlpha);
        vertex(vertices, pose, end.subtract(toWidth), color, toAlpha);
        vertex(vertices, pose, end.add(toWidth), color, toAlpha);
        vertex(vertices, pose, start.add(fromWidth), color, fromAlpha);
    }

    private static void lightning(Matrix4f matrix, VertexConsumer vertices, double time) {
        // Item-local diagonal runs from the hilt to the tip. Orbit this axis, not the camera.
        for (int strand = 0; strand < 2; strand++) {
            double clock = time + strand * 8;
            int cycle = (int) (clock / 16);
            double phase = clock % 16;
            if (phase >= 7) continue;
            int alpha = (int) (215 * Math.sin(Math.PI * phase / 7));
            Vec3 previous = boltPoint(strand, cycle, 0);
            for (int i = 1; i <= 12; i++) {
                Vec3 next = boltPoint(strand, cycle, i);
                Vec3 direction = next.subtract(previous).normalize();
                Vec3 width = direction.cross(new Vec3(0, 0, 1)).normalize();
                if (width.lengthSqr() < 1e-6) width = direction.cross(new Vec3(1, 0, 0)).normalize();
                strip(vertices, matrix, previous, next, width.scale(.022), 0x7971ff, alpha / 3, alpha / 3);
                strip(vertices, matrix, previous, next, width.scale(.008), 0xc4e9ff, alpha, alpha);
                strip(vertices, matrix, previous, next, direction.cross(width).scale(.008), 0xc4e9ff, alpha, alpha);
                previous = next;
            }
        }
    }

    private static Vec3 boltPoint(int strand, int cycle, int index) {
        double part = index / 12.0;
        double angle = part * Math.PI * 3 + cycle * 1.19 + strand * Math.PI;
        double radial = .10 + .045 * Math.sin(index * 15.7 + cycle * 2.9 + strand);
        double side = Math.cos(angle) * radial;
        return new Vec3(.12 + .76 * part + side, .12 + .76 * part - side, .5 + Math.sin(angle) * radial);
    }

    private static int alpha(double distance) {
        double pulse = Math.max(0, 1 - Math.abs(distance) / .18);
        return (int) (240 * pulse * pulse);
    }

    private static int brighten(int color, double amount) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = (color >> shift) & 255;
            result |= (int) Math.round(channel + (255 - channel) * amount) << shift;
        }
        return result;
    }

    private static void strip(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 width,
                              int color, int alpha0, int alpha1) {
        vertex(vertices, matrix, a.subtract(width), color, alpha0);
        vertex(vertices, matrix, b.subtract(width), color, alpha1);
        vertex(vertices, matrix, b.add(width), color, alpha1);
        vertex(vertices, matrix, a.add(width), color, alpha0);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 point, int color, int alpha) {
        vertices.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).endVertex();
    }
}
