package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.ArtificeWardState;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class ArtificeWardRenderer {
    private static final RenderType SHIELD = RenderType.entityTranslucent(
            TinkersNewlife.prefix("textures/entity/effect/artifice_ward.png"));
    private static final Map<Integer, WardView> VIEWS = new HashMap<>();
    private static ClientLevel world;

    private ArtificeWardRenderer() {}

    public static void receive(PacketArtificeWard packet) {
        ClientLevel level = Minecraft.getInstance().level;
        updateWorld(level);
        if (level == null) return;
        if (packet.mask() == 0) VIEWS.remove(packet.entity());
        else VIEWS.put(packet.entity(), new WardView(packet, level.getGameTime()));
    }

    public static boolean isProtected(Player player) {
        if (!player.isAlive() || player.level() != world) return false;
        WardView view = VIEWS.get(player.getId());
        return view != null && view.packet().progress() >= 1F && world.getGameTime() - view.received() <= 40;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        updateWorld(mc.level);
        if (world == null || VIEWS.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        float partial = event.getPartialTick();
        long time = world.getGameTime();
        VIEWS.values().removeIf(view -> time - view.received() > 40);
        for (WardView view : VIEWS.values()) {
            var ward = view.packet();
            if (!(world.getEntity(ward.entity()) instanceof Player player)
                    || !player.isAlive() || player.distanceToSqr(camera) > 48 * 48) continue;
            var origin = player.getPosition(partial).subtract(camera);
            float progress = Mth.clamp(ward.progress(), 0, 1);
            float half = .44F * (.72F + progress * .28F);
            int alpha = (int) (255 * (.28F + progress * .72F));
            float bottom = half - 2 * half * progress;
            var consumer = buffers.getBuffer(SHIELD);
            for (int i = 0; i < ward.slots(); i++) {
                if ((ward.mask() & (1 << i)) == 0) continue;
                double angle = (time - ward.started() + partial) * .055 + 2 * Math.PI * i / ward.slots();
                pose.pushPose();
                pose.translate(origin.x + ArtificeWardState.ORBIT_RADIUS * Math.cos(angle),
                        origin.y + ArtificeWardState.orbitHeight(player),
                        origin.z + ArtificeWardState.ORBIT_RADIUS * Math.sin(angle));
                pose.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - angle)));
                var matrix = pose.last().pose();
                var normal = pose.last().normal();
                consumer.vertex(matrix, -half, bottom, 0).color(255, 255, 255, alpha).uv(0, progress)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
                consumer.vertex(matrix, half, bottom, 0).color(255, 255, 255, alpha).uv(1, progress)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
                consumer.vertex(matrix, half, half, 0).color(255, 255, 255, alpha).uv(1, 0)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
                consumer.vertex(matrix, -half, half, 0).color(255, 255, 255, alpha).uv(0, 0)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
                pose.popPose();
            }
        }
        buffers.endBatch(SHIELD);
    }

    private static void updateWorld(ClientLevel level) {
        if (world != level) {
            VIEWS.clear();
            world = level;
        }
    }

    private record WardView(PacketArtificeWard packet, long received) {}
}
