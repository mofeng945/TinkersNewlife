package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.RenderStateAccess;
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
import slimeknights.tconstruct.library.modifiers.ModifierId;

/** Procedural model-space effects; has no gameplay state and never runs in the item GUI. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class DragonStaffSouls {
    private static final net.minecraft.resources.ResourceLocation SLOTS = TinkersNewlife.prefix("dragon_staff_slots");
    private static final ModifierId TRAIT = new ModifierId(TinkersNewlife.prefix(DragonStaffTrait.MODIFIER_ID));
    private static final int[] COLORS = {0xff6930, 0x91ecff, 0xc19bff};
    // These slot indicators are overlays anchored to the held model, not world lights.
    private static final RenderType LIGHT = RenderType.create("tinkersnewlife:dragon_staff_souls", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateAccess.POSITION_COLOR_SHADER).setTransparencyState(RenderStateAccess.LIGHTNING_TRANSPARENCY)
                    // Submit after the model, but let its depth hide the far eye and rear orbit.
                    .setDepthTestState(RenderStateAccess.LEQUAL_DEPTH_TEST).setCullState(RenderStateAccess.NO_CULL)
                    .setWriteMaskState(RenderStateAccess.COLOR_WRITE).createCompositeState(false));

    private DragonStaffSouls() {}

    private record Overlay(ItemStack stack, PoseStack pose, ItemDisplayContext view) {}
    private static final java.util.List<Overlay> HAND = new java.util.ArrayList<>();
    private static final java.util.List<Overlay> WORLD = new java.util.ArrayList<>();

    public static void enqueue(ItemStack stack, ItemDisplayContext view, PoseStack source) {
        if (!(stack.getItem() instanceof DragonStaffItem)) return;
        var queue = switch (view) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> HAND;
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> WORLD;
            default -> null;
        };
        if (queue == null || queue.size() >= 128) return;
        PoseStack captured = new PoseStack();
        captured.last().pose().set(source.last().pose());
        queue.add(new Overlay(stack, captured, view));
    }

    public static void flushHand(MultiBufferSource.BufferSource buffers) { flush(HAND, buffers); }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void afterEntities(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            flush(WORLD, Minecraft.getInstance().renderBuffers().bufferSource());
        }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void endFrame(net.minecraftforge.event.TickEvent.RenderTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) { WORLD.clear(); HAND.clear(); }
    }

    private static void flush(java.util.List<Overlay> queue, MultiBufferSource.BufferSource buffers) {
        if (queue.isEmpty()) return;
        try {
            for (var overlay : queue) render(overlay.stack(), overlay.view(), overlay.pose(), buffers);
            buffers.endBatch(LIGHT);
        } finally { queue.clear(); }
    }

    private static void render(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers) {
        if (context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && context != ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;
        if (!(stack.getItem() instanceof DragonStaffItem) || stack.getTag() == null) return;
        var tool = ToolHelper.getToolStack(stack);
        if (tool == null || !(tool.getPersistentData().get(SLOTS) instanceof ListTag slots)) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long tick = level.getGameTime();
        double time = tick % 24000 + Minecraft.getInstance().getFrameTime();
        var data = tool.getPersistentData();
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
        boolean full = active > 0 && active >= DragonStaffTrait.getMaxSlots(Math.max(1, ToolHelper.getActiveModifierLevel(tool, TRAIT)));
        var vertices = buffers.getBuffer(LIGHT);
        var matrix = pose.last().pose();
        int total = count + (echo ? 1 : 0);
        for (int i = 0; i < total; ++i) {
            var entry = slots.getCompound(i);
            int kind = i == count ? lost : species(entry.getString("type"));
            if (kind < 0) continue;
            boolean bright = i < count && stored(entry);
            double a = time * .11 + i * Math.PI * 2 / total;
            int opacity = i == count ? (int)(125 * (1 - lossAge / 30)) : bright ? 245 : 168;
            // Orbit the iron collar at the neck, outside the skull and the upper mounting wrap.
            orb(vertices, matrix, 7.92 + 3.65 * Math.cos(a), 21.93 + .12 * Math.sin(a * 2), 8 + 3.65 * Math.sin(a),
                    bright ? .46 : .35, bright ? COLORS[kind] : (COLORS[kind] & 0xfcfcfc) >> 2, opacity);
        }
        for (int side : new int[]{-1, 1}) for (int kind = 0; kind < 3; ++kind) {
            if ((mask & (1 << kind)) == 0) continue;
            double pulse = .55 + .45 * Math.sin(time * .24 + kind * 2.1);
            // Between the recessed wall (z 6.2/9.8) and the outer rim, not inside either solid.
            double x = 6.85 + (kind - 1) * .30, z = 8 + side * 2.24;
            int color = COLORS[kind];
            orb(vertices, matrix, x, 26.4, z, .23 + pulse * .10, color, (int)(110 + pulse * 135));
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
