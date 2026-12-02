package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.handler.DragonStaffHandler;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.content.modifier.DragonStaffTrait;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Procedural model-space effects; has no gameplay state and never runs in the item GUI. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class DragonStaffSouls {
    private static final net.minecraft.resources.ResourceLocation SLOTS = TinkersNewlife.prefix("dragon_staff_slots");
    private static final int RUNE_LEVEL = 5;
    private static final int FLOW_PERIOD = 96;
    private static final double TAU = 2 * Math.PI;
    private static final int[] COLORS = {0xff6930, 0x91ecff, 0xc19bff};
    // The light overlays follow the item model's final transform.
    private static final RenderType LIGHT = RenderType.create("tinkersnewlife:dragon_staff_souls", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateAccess.POSITION_COLOR_SHADER).setTransparencyState(RenderStateAccess.LIGHTNING_TRANSPARENCY)
                    // Submit after the model, but let its depth hide the far eye and rear orbit.
                    .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST).setCullState(RenderStateAccess.NO_CULL)
                    .setWriteMaskState(RenderStateAccess.COLOR_WRITE).createCompositeState(false));

    private DragonStaffSouls() {}

    private record Overlay(ItemStack stack, PoseStack pose) {}
    private static final java.util.List<Overlay> HAND = new java.util.ArrayList<>();
    private static final java.util.List<Overlay> WORLD = new java.util.ArrayList<>();

    public static void enqueue(ItemStack stack, ItemDisplayContext view, PoseStack source) {
        if (!(stack.getItem() instanceof DragonStaffItem)) return;
        var queue = switch (view) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> HAND;
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND, FIXED, GROUND -> WORLD;
            default -> null;
        };
        if (queue == null || queue.size() >= 128) return;
        PoseStack captured = new PoseStack();
        captured.last().pose().set(source.last().pose());
        captured.last().normal().set(source.last().normal());
        queue.add(new Overlay(stack, captured));
    }

    public static void flushHand() { flush(HAND); }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void afterEntities(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            flush(WORLD);
        }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void endFrame(net.minecraftforge.event.TickEvent.RenderTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) { WORLD.clear(); HAND.clear(); }
    }

    private static final class OverlayBuffers {
        static final MultiBufferSource.BufferSource INSTANCE = MultiBufferSource.immediate(new BufferBuilder(4096));
    }

    private static void flush(java.util.List<Overlay> queue) {
        if (queue.isEmpty()) return;
        var effects = OverlayBuffers.INSTANCE;
        try {
            for (var overlay : queue) render(overlay.stack(), overlay.pose(), effects);
        } finally {
            queue.clear();
            effects.endBatch();
        }
    }

    private static void render(ItemStack stack, PoseStack pose, MultiBufferSource buffers) {
        if (!(stack.getItem() instanceof DragonStaffItem) || stack.getTag() == null) return;
        var tool = ToolHelper.getToolStack(stack);
        if (tool == null) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long tick = level.getGameTime();
        float partialTick = Minecraft.getInstance().getFrameTime();
        double time = tick % 24000 + partialTick;
        int staffLevel = ToolHelper.getActiveModifierLevel(tool, Modifiers.DRAGON_STAFF.getId());
        var matrix = pose.last().pose();
        if (staffLevel >= RUNE_LEVEL) {
            double cycle = (tick % FLOW_PERIOD + (double) partialTick) / FLOW_PERIOD;
            shaftRunes(buffers.getBuffer(LIGHT), matrix, cycle);
        }
        var data = tool.getPersistentData();
        if (!(data.get(SLOTS) instanceof ListTag slots)) return;
        int lost = species(data.getString(DragonStaffHandler.DRAGON_SOUL_LOSS));
        double lossAge = data.get(DragonStaffHandler.DRAGON_SOUL_LOSS_TIME) instanceof LongTag loss ? tick - loss.getAsLong() : -1;
        boolean echo = lost >= 0 && lossAge >= 0 && lossAge < 30;
        int count = Math.min(slots.size(), 128);
        if (count == 0 && !echo) return;
        int active = 0, mask = 0;
        for (int i = 0; i < count; ++i) {
            var entry = slots.getCompound(i);
            int kind = species(entry.getString("type"));
            if (kind >= 0 && stored(entry)) { active++; mask |= 1 << kind; }
        }
        boolean full = active > 0 && active >= DragonStaffTrait.getMaxSlots(Math.max(1, staffLevel));
        var vertices = buffers.getBuffer(LIGHT);
        int total = count + (echo ? 1 : 0);
        for (int i = 0; i < total; ++i) {
            var entry = slots.getCompound(i);
            int kind = i == count ? lost : species(entry.getString("type"));
            if (kind < 0) continue;
            boolean bright = i < count && stored(entry);
            double a = time * .11 + i * Math.PI * 2 / total;
            int opacity = i == count ? (int)(125 * (1 - lossAge / 30)) : bright ? 245 : 168;
            // Orbit the iron collar at the neck, outside the skull and the upper mounting wrap.
            double x = 7.92 + 3.65 * Math.cos(a), y = 21.93 + .12 * Math.sin(a * 2), z = 8 + 3.65 * Math.sin(a);
            double spin = time + i * 3;
            boolean rendered = bright && chargeModel(kind, pose, buffers, x, y, z, spin);
            vertices = buffers.getBuffer(LIGHT);
            if (rendered) {
                chargeAura(vertices, matrix, x, y, z, kind, spin);
                orbitWake(vertices, matrix, a, kind, spin);
            } else {
                orb(vertices, matrix, x, y, z, bright ? .46 : .35,
                        bright ? COLORS[kind] : (COLORS[kind] & 0xfcfcfc) >> 2, opacity);
            }
        }
        for (int side : new int[]{-1, 1}) for (int kind = 0; kind < 3; ++kind) {
            if ((mask & (1 << kind)) == 0) continue;
            double pulse = .55 + .45 * Math.sin(time * .24 + kind * 2.1);
            // Between the recessed wall (z 6.2/9.8) and the outer rim, not inside either solid.
            double x = 6.85 + (kind - 1) * .30, z = 8 + side * 2.24;
            int color = COLORS[kind];
            orb(vertices, matrix, x, 26.4, z, .23 + pulse * .10, color, (int)(110 + pulse * 135));
            if (full) ribbon(vertices, matrix, x, 26.4, z, side, kind, color, time);
            for (int spark = 0; spark < (full ? 6 : 2); spark++) {
                double p = (time * .09 + spark / (full ? 6.0 : 2.0)) % 1;
                double dx = Math.sin(time * .3 + spark * 2) * p * .8;
                double reach = full ? 1 : .16;
                dx *= reach;
                double dz = side * (.13 + p * 2.05) * reach;
                double y = 26.4 + (kind == 0 ? 2.35 : kind == 1 ? -1.15 : .65) * p * reach;
                if (kind == 2) {
                    triangle(vertices, matrix, color, 230, x, 26.4, z, x+dx, y+.16, z+dz, x+dx+.10, y-.03, z+dz);
                } else orb(vertices, matrix, x + dx, y, z + dz, (kind == 0 ? .25 : .16) * (1 - .7 * p), color, (int)(225 * (1 - p)));
            }
        }
    }

    private static final double[] RUNE_HEIGHTS = {-.3, 2.1, 5.5, 7.9, 11.2, 13.4, 17.7, 19.9};
    // Each group of four coordinates describes one stroke on the model face.
    private static final double[][] RUNE_STROKES = {
            {0, -.62, .29, 0, .29, 0, 0, .62, 0, .62, -.29, 0, -.29, 0, 0, -.62, -.16, 0, .16, 0},
            {0, -.60, 0, .60, 0, .56, -.28, .20, 0, .56, .28, .20, -.26, -.19, .26, -.19},
            {-.28, .48, .25, .48, .25, .48, -.23, -.08, -.23, -.08, .25, -.08, .25, -.08, -.10, -.58}
    };

    private static void shaftRunes(VertexConsumer vertices, Matrix4f matrix, double cycle) {
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < RUNE_HEIGHTS.length; i++) {
                double y = RUNE_HEIGHTS[i];
                double phase = (y + 2) / 24 - cycle;
                double glow = flowPulse(phase);
                int color = flowColor(cycle, phase);
                int alpha = (int) (27 + 192 * glow);
                double z = 8 + side * shaftFace(y);
                double[] rune = RUNE_STROKES[i % RUNE_STROKES.length];
                for (int stroke = 0; stroke < rune.length; stroke += 4) {
                    shaftStroke(vertices, matrix, 7.92 + side * rune[stroke], y + rune[stroke + 1], z,
                            7.92 + side * rune[stroke + 2], y + rune[stroke + 3], z, .047, color, alpha);
                }
            }
            for (int i = 0; i < 48; i++) {
                double y = -1.8 + i * .48;
                double next = y + .48;
                double phase = (y + 2) / 24 - cycle;
                double glow = flowPulse(phase);
                if (glow < .025) continue;
                shaftStroke(vertices, matrix, 7.92 + side * (.47 + .07 * Math.sin(y * .75)), y, 8 + side * shaftFace(y),
                        7.92 + side * (.47 + .07 * Math.sin(next * .75)), next, 8 + side * shaftFace(next),
                        .035 + .045 * glow, flowColor(cycle, phase), (int) (156 * glow));
            }
            for (int i = 0; i < 3; i++) {
                double age = cycle + i * .19 + side * .08;
                age -= Math.floor(age);
                if (age >= .34) continue;
                double drift = age / .34;
                orb(vertices, matrix, 7.92 + side * (.32 + .5 * drift), 21.8 + drift * 1.45,
                        8 + side * (1.23 + drift * .55), .08 + .06 * (1 - drift),
                        flowColor(cycle, i / 3.0), (int) (140 * Math.sin(Math.PI * drift)));
            }
        }
    }

    private static double flowPulse(double phase) {
        double wave = .5 + .5 * Math.cos(TAU * phase);
        return wave * wave * wave * wave;
    }

    private static double shaftFace(double y) {
        if (y >= 3.32 && y <= 10.04) return 1.43;
        if (y >= 14.54 && y <= 16.6) return 1.12;
        if (y >= 21.58) return 1.24;
        return .86;
    }

    private static void shaftStroke(VertexConsumer vertices, Matrix4f matrix, double x0, double y0, double z0,
                                    double x1, double y1, double z1, double width, int color, int alpha) {
        double length = Math.hypot(x1 - x0, y1 - y0);
        double dx = (y1 - y0) * width / length;
        double dy = (x0 - x1) * width / length;
        vertex(vertices, matrix, color, alpha, x0 - dx, y0 - dy, z0);
        vertex(vertices, matrix, color, alpha, x1 - dx, y1 - dy, z1);
        vertex(vertices, matrix, color, alpha, x1 + dx, y1 + dy, z1);
        vertex(vertices, matrix, color, alpha, x0 + dx, y0 + dy, z0);
    }

    private static int flowColor(double cycle, double phase) {
        double hue = cycle + .10 * Math.sin(TAU * phase);
        double step = (hue - Math.floor(hue)) * COLORS.length;
        int index = Math.min((int) step, COLORS.length - 1);
        double blend = step - index;
        blend = blend * blend * (3 - 2 * blend);
        int from = COLORS[index], to = COLORS[(index + 1) % COLORS.length];
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >> shift) & 255, b = (to >> shift) & 255;
            color |= (int) Math.round(a + (b - a) * blend) << shift;
        }
        return color;
    }

    private static final net.minecraft.resources.ResourceLocation ICE = new net.minecraft.resources.ResourceLocation("iceandfire", "dragon_ice");
    private static final net.minecraft.resources.ResourceLocation CORE = new net.minecraft.resources.ResourceLocation("iceandfire", "textures/models/lightningdragon/charge_core.png");
    private static final net.minecraft.resources.ResourceLocation SHELL = new net.minecraft.resources.ResourceLocation("iceandfire", "textures/models/lightningdragon/charge.png");

    private static final class LightningModel {
        static final net.minecraft.client.model.Model INSTANCE = load();
        private static net.minecraft.client.model.Model load() {
            try {
                return (net.minecraft.client.model.Model) Class.forName("com.github.alexthe666.iceandfire.client.model.ModelDreadLichSkull")
                        .getConstructor().newInstance();
            } catch (ReflectiveOperationException | LinkageError | ClassCastException unavailable) {
                return null;
            }
        }
    }

    private static boolean chargeModel(int kind, PoseStack pose, MultiBufferSource buffers,
                                       double x, double y, double z, double time) {
        var mc = Minecraft.getInstance();
        var block = kind == 0 ? net.minecraft.world.level.block.Blocks.MAGMA_BLOCK
                : kind == 1 ? net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(ICE) : null;
        if (kind != 2 && (block == null || block == net.minecraft.world.level.block.Blocks.AIR)
                || kind == 2 && LightningModel.INSTANCE == null) return false;
        int light = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        try {
            pose.translate(x / 16, y / 16, z / 16);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float)(time * 9 % 360)));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(23));
            if (kind != 2) {
                pose.scale(.038f, .038f, .038f);
                pose.translate(-.5, -.5, -.5);
                mc.getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers, light, overlay);
            } else {
                pose.scale(.115f, .115f, .115f);
                pose.translate(0, .25, 0);
                LightningModel.INSTANCE.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(CORE)),
                        light, overlay, 1, 1, 1, .92f);
                pose.scale(1.18f, 1.18f, 1.18f);
                LightningModel.INSTANCE.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(SHELL)),
                        light, overlay, 1, 1, 1, .46f);
            }
        } finally { pose.popPose(); }
        return true;
    }

    private static void orbitWake(VertexConsumer v, Matrix4f m, double angle, int kind, double time) {
        int color = COLORS[kind];
        for (int i = 0; i < 7; i++) {
            double a = angle - i * .12, b = a - .12;
            double ax = 7.92 + 3.65 * Math.cos(a), az = 8 + 3.65 * Math.sin(a);
            double bx = 7.92 + 3.65 * Math.cos(b), bz = 8 + 3.65 * Math.sin(b);
            double ay = 21.93 + .12 * Math.sin(a * 2), by = 21.93 + .12 * Math.sin(b * 2);
            double w = .24 * (7 - i) / 7, next = .24 * (6 - i) / 7;
            int alpha = (int)((7 - i) * (15 + 4 * Math.sin(time * .25)));
            int endAlpha = alpha * (6 - i) / (7 - i);
            vertex(v, m, color, alpha, ax, ay - w, az);
            vertex(v, m, color, endAlpha, bx, by - next, bz);
            vertex(v, m, color, endAlpha, bx, by + next, bz);
            vertex(v, m, color, alpha, ax, ay + w, az);
            vertex(v, m, color, alpha, ax + w * Math.cos(a), ay, az + w * Math.sin(a));
            vertex(v, m, color, endAlpha, bx + next * Math.cos(b), by, bz + next * Math.sin(b));
            vertex(v, m, color, endAlpha, bx - next * Math.cos(b), by, bz - next * Math.sin(b));
            vertex(v, m, color, alpha, ax - w * Math.cos(a), ay, az - w * Math.sin(a));
        }
    }

    private static void chargeAura(VertexConsumer v, Matrix4f m, double x, double y, double z, int kind, double time) {
        int color = COLORS[kind];
        double pulse = .5 + .5 * Math.sin(time * .27);
        double radius = (kind == 2 ? .74 : .65) + .10 * pulse;
        // Two short curved trails, tilted in opposite directions, give the tiny core a rounded silhouette.
        for (int arc = 0; arc < 2; arc++) {
            for (int i = 0; i < 8; i++) {
                double a = time * .18 + arc * Math.PI + i * .22, b = a + .22;
                double ay = y + Math.sin(a) * radius * (arc == 0 ? .48 : -.62);
                double by = y + Math.sin(b) * radius * (arc == 0 ? .48 : -.62);
                double ax = x + Math.cos(a) * radius, bx = x + Math.cos(b) * radius;
                double az = z + Math.sin(a) * radius, bz = z + Math.sin(b) * radius;
                int alpha = 130 - i * 14;
                double width = .085 - i * .007;
                vertex(v,m,color,alpha,ax,ay,az); vertex(v,m,color,alpha - 12,bx,by,bz);
                vertex(v,m,color,0,bx,by+width,bz); vertex(v,m,color,0,ax,ay+width,az);
            }
        }
        for (int i = 0; i < 3; i++) {
            double a = time * .23 + i * Math.PI * 2 / 3;
            double lift = .28 * Math.sin(a * 2) + (kind == 0 ? .17 : kind == 1 ? -.12 : 0);
            orb(v, m, x + radius * Math.cos(a), y + lift, z + radius * Math.sin(a),
                    .065 + .035 * pulse, color, 157);
        }
    }

    private static void ribbon(VertexConsumer v, Matrix4f m, double x, double y, double z, int side,
                               int kind, int color, double time) {
        for (int i = 0; i < 12; i++) {
            double a = i / 12.0, b = (i + 1) / 12.0;
            double ax = x - a * 3.2 + Math.sin(time * .32 - a * 8 + kind) * a * .55;
            double bx = x - b * 3.2 + Math.sin(time * .32 - b * 8 + kind) * b * .55;
            double ay = y + a * (kind == 0 ? 1.9 : kind == 1 ? -.6 : .8);
            double by = y + b * (kind == 0 ? 1.9 : kind == 1 ? -.6 : .8);
            double az = z + side * a * 2.4, bz = z + side * b * 2.4;
            double aw = .18 * (1 - a), bw = .18 * (1 - b);
            int aa = (int)(208 * (1 - a)), ba = (int)(208 * (1 - b));
            vertex(v,m,color,aa,ax,ay-aw,az); vertex(v,m,color,ba,bx,by-bw,bz);
            vertex(v,m,color,ba,bx,by+bw,bz); vertex(v,m,color,aa,ax,ay+aw,az);
        }
    }

    private static boolean stored(net.minecraft.nbt.CompoundTag tag) {
        return tag.getInt("state") == 1 && !tag.contains("TnlDragonReviveAt");
    }
    private static int species(String id) {
        return switch (id) { case "iceandfire:fire_dragon" -> 0; case "iceandfire:ice_dragon" -> 1;
            case "iceandfire:lightning_dragon" -> 2; default -> -1; };
    }
    private static void orb(VertexConsumer v, Matrix4f m, double x, double y, double z, double r, int rgb, int alpha) {
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2, b = a + Math.PI / 2;
            double x1 = x+r*Math.cos(a), z1 = z+r*Math.sin(a), x2 = x+r*Math.cos(b), z2 = z+r*Math.sin(b);
            triangle(v,m,rgb,alpha,x,y+r,z,x1,y,z1,x2,y,z2);
            triangle(v,m,(rgb & 0xfefefe) >> 1,alpha,x,y-r,z,x2,y,z2,x1,y,z1);
        }
    }
    private static void triangle(VertexConsumer v, Matrix4f m, int c, int a, double x, double y, double z,
                                 double x1, double y1, double z1, double x2, double y2, double z2) {
        vertex(v,m,c,a,x,y,z); vertex(v,m,c,a,x1,y1,z1); vertex(v,m,c,a,x2,y2,z2); vertex(v,m,c,a,x2,y2,z2);
    }
    private static void vertex(VertexConsumer v, Matrix4f m, int c, int a, double x, double y, double z) {
        v.vertex(m,(float)(x/16),(float)(y/16),(float)(z/16)).color(c>>16&255,c>>8&255,c&255,a).endVertex();
    }
}
