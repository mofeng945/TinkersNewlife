package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class MeltingHellRenderer {
    private static final RenderType FLOOR = RenderType.entityCutoutNoCull(
            new ResourceLocation("tconstruct", "textures/block/smeltery/seared/bricks.png"));
    private static final RenderType WALL = RenderType.entityTranslucent(
            new ResourceLocation("tconstruct", "textures/block/foundry/scorched/bricks.png"));
    private static final Set<PacketMeltingHell> DOMAINS = new HashSet<>();
    private static ClientLevel world;

    private MeltingHellRenderer() {}

    public static void receive(PacketMeltingHell packet) {
        updateWorld(Minecraft.getInstance().level);
        DOMAINS.removeIf(domain -> domain.owner().equals(packet.owner()) && domain.start() == packet.start());
        if (world != null && packet.end() > world.getGameTime()) DOMAINS.add(packet);
    }

    private static void updateWorld(ClientLevel level) {
        if (world != level) {
            DOMAINS.clear();
            world = level;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft minecraft = Minecraft.getInstance();
        updateWorld(minecraft.level);
        if (world == null || DOMAINS.isEmpty()) return;
        long now = world.getGameTime();
        DOMAINS.removeIf(domain -> domain.end() <= now);
        var buffers = minecraft.renderBuffers().bufferSource();
        var camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        for (var domain : DOMAINS) {
            float size = domain.size();
            int radius = domain.size() / 2;
            var base = domain.center().offset(-radius, -radius, -radius);
            pose.pushPose();
            pose.translate(base.getX() - camera.x, base.getY() - camera.y, base.getZ() - camera.z);
            var transform = pose.last();
            var floor = buffers.getBuffer(FLOOR);
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    var column = base.offset(x, 0, z);
                    float y = 0.002f;
                    for (int dy = radius; dy >= -1; dy--) {
                        var block = column.above(dy);
                        var state = world.getBlockState(block);
                        var shape = state.getCollisionShape(world, block);
                        if (!shape.isEmpty()) {
                            y = dy + (float) shape.max(net.minecraft.core.Direction.Axis.Y) + 0.002f;
                            break;
                        }
                    }
                    quad(floor, transform, x, y, z, 0, 0, 1, 1, 0, 0, 1, 0, 255);
                }
            }
            var wall = buffers.getBuffer(WALL);
            float phase = ((now - domain.start() + event.getPartialTick()) * 0.045f) % 1;
            for (int face = 0; face < 4; face++) {
                float dx = face % 2 == 0 ? 1 : 0;
                float dz = 1 - dx;
                float edge = face < 2 ? 0 : size;
                for (int row = 0; row < size; row++) {
                    for (int col = 0; col < size; col++) {
                        int alpha = (int) (78 + 32 * Math.sin((row - phase) * 2 + col * 0.7));
                        quad(wall, transform, dx * col + dz * edge, row, dz * col + dx * edge,
                                dx, 0, dz, 0, 1, 0, 0, phase, alpha);
                    }
                }
            }
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    quad(wall, transform, x, size, z, 0, 0, 1, 1, 0, 0, phase, 0, 52);
                }
            }
            pose.popPose();
        }
        buffers.endBatch(FLOOR);
        buffers.endBatch(WALL);
    }

    private static void quad(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
                             float ux, float uy, float uz, float vx, float vy, float vz,
                             float u, float v, int alpha) {
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        vertex(vertices, pose, x, y, z, u, v, alpha, nx, ny, nz);
        vertex(vertices, pose, x + ux, y + uy, z + uz, u + 1, v, alpha, nx, ny, nz);
        vertex(vertices, pose, x + ux + vx, y + uy + vy, z + uz + vz, u + 1, v + 1, alpha, nx, ny, nz);
        vertex(vertices, pose, x + vx, y + vy, z + vz, u, v + 1, alpha, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int alpha, float nx, float ny, float nz) {
        vertices.vertex(pose.pose(), x, y, z).color(255, 255, 255, alpha).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), nx, ny, nz).endVertex();
    }
}
