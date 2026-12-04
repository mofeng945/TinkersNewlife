package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorColors;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModularStaffRenderer {
    private static final ResourceLocation MESH = TinkersNewlife.prefix("item_meshes/modular_staff.mesh");
    private static final String TEXTURE = "item/tool/modular_staff_mesh/";
    private static final String[] PARTS = {"head", "binding", "handle1", "handle2"};
    private static final float GRIP_CENTER = 30.7F;
    private static final Paint[] DEFAULT_PAINT = new Paint[PARTS.length];
    private static final Map<MaterialKey, Paint> PAINTS = new LinkedHashMap<>(32, .75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<MaterialKey, Paint> entry) {
            return size() > 128;
        }
    };
    private static ResourceManager resources;
    private static List<Batch> batches = List.of();

    static {
        for (int slot = 0; slot < PARTS.length; slot++) {
            DEFAULT_PAINT[slot] = new Paint(texture(TEXTURE + PARTS[slot] + ".png"), 1, 1, 1);
        }
    }

    private ModularStaffRenderer() {}

    @SubscribeEvent
    public static void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            resources = manager;
            PAINTS.clear();
            try {
                batches = readMesh(manager);
            } catch (IOException ex) {
                batches = List.of();
                com.mojang.logging.LogUtils.getLogger().error("Could not load modular staff mesh", ex);
            }
        });
    }

    public static boolean render(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (batches.isEmpty()) return false;
        switch (view) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND,
                 THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND, GROUND, FIXED -> {}
            default -> { return false; }
        }

        var tool = ToolHelper.getToolStack(stack);
        boolean broken = tool != null && tool.isBroken();
        Paint[] paints = new Paint[PARTS.length];
        for (int slot = 0; slot < PARTS.length; slot++) {
            String id = WizardArmorTextures.materialIdOf(stack, slot);
            paints[slot] = id == null ? DEFAULT_PAINT[slot]
                    : PAINTS.computeIfAbsent(new MaterialKey(slot, id), ModularStaffRenderer::resolvePaint);
        }
        float phase = broken ? 0 : (System.nanoTime() / 1_000_000L % 4800L) / 4800F;
        pose.pushPose();
        try {
            applyDisplay(pose, view, left);
            for (Batch batch : batches) {
                pose.pushPose();
                try {
                    switch (batch.layer) {
                        case ROTOR -> rotateAround(pose, 55.8F, 720 * phase);
                        case ORBIT -> {
                            pose.translate(0, .4 * Math.sin(phase * Math.PI * 4), 0);
                            pose.translate(0, 54.5, 0);
                            pose.mulPose(Axis.ZP.rotationDegrees(-19));
                            pose.mulPose(Axis.YP.rotationDegrees(360 * phase));
                            pose.translate(0, -54.5, 0);
                        }
                        default -> {}
                    }
                    Paint paint = paints[batch.slot];
                    RenderType type = batch.layer == Layer.SHELL ? RenderType.entityTranslucentCull(paint.texture)
                            : RenderType.entityCutout(paint.texture);
                    int packedLight = batch.layer == Layer.ROTOR && !broken ? LightTexture.FULL_BRIGHT : light;
                    draw(batch, pose.last(), buffers.getBuffer(type), paint, broken ? .54F : 1F, packedLight, overlay);
                } finally {
                    pose.popPose();
                }
            }
        } finally {
            pose.popPose();
        }
        return true;
    }

    private static void applyDisplay(PoseStack pose, ItemDisplayContext view, boolean left) {
        float side = left ? -1 : 1;
        switch (view) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                pose.translate(-.12F * side, -.06F, -.19F);
                pose.mulPose(Axis.ZP.rotationDegrees(16 * side));
                pose.mulPose(Axis.XP.rotationDegrees(-13));
                pose.mulPose(Axis.YP.rotationDegrees(-23 * side));
                pose.scale(.0155F, .0155F, .0155F);
                pose.translate(0, -GRIP_CENTER, 0);
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                // Undo the lateral and depth offsets of ItemInHandLayer at the palm.
                pose.translate(-side / 16F, -.125F, .0625F);
                pose.mulPose(Axis.ZP.rotationDegrees(-9 * side));
                pose.mulPose(Axis.XP.rotationDegrees(68));
                pose.mulPose(Axis.YP.rotationDegrees(22 * side));
                pose.scale(.0235F, .0235F, .0235F);
                pose.translate(0, -GRIP_CENTER, 0);
            }
            case GROUND -> {
                pose.translate(0, .06, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(-57));
                pose.scale(.011F, .011F, .011F);
                pose.translate(0, -32, 0);
            }
            case FIXED -> {
                pose.mulPose(Axis.ZP.rotationDegrees(-30));
                pose.scale(.013F, .013F, .013F);
                pose.translate(0, -32, 0);
            }
            default -> {}
        }
    }

    private static void rotateAround(PoseStack pose, float y, float degrees) {
        pose.translate(0, y, 0);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        pose.translate(0, -y, 0);
    }

    private static void draw(Batch batch, PoseStack.Pose pose, VertexConsumer output, Paint paint,
                             float brightness, int light, int overlay) {
        for (Triangle triangle : batch.triangles) {
            float shade = brightness * triangle.shade;
            vertex(output, pose, triangle.a, triangle, paint, shade, light, overlay);
            vertex(output, pose, triangle.b, triangle, paint, shade, light, overlay);
            vertex(output, pose, triangle.c, triangle, paint, shade, light, overlay);
            // The entity render type consumes quads. The repeated corner degenerates the second triangle.
            vertex(output, pose, triangle.c, triangle, paint, shade, light, overlay);
        }
    }

    private static void vertex(VertexConsumer output, PoseStack.Pose pose, Vertex point, Triangle face,
                               Paint paint, float shade, int light, int overlay) {
        output.vertex(pose.pose(), point.x, point.y, point.z)
                .color(paint.red * shade, paint.green * shade, paint.blue * shade, 1F)
                .uv(point.u, point.v).overlayCoords(overlay).uv2(light)
                .normal(pose.normal(), face.nx, face.ny, face.nz).endVertex();
    }

    private static Paint resolvePaint(MaterialKey key) {
        String path = WizardArmorTextures.generatedTexturePath(TEXTURE + PARTS[key.slot], key.id);
        if (path != null) {
            ResourceLocation generated = texture(path);
            if (resources.getResource(generated).isPresent()) return new Paint(generated, 1, 1, 1);
        }
        float[] color = WizardArmorColors.ofId(key.id);
        return color == null ? DEFAULT_PAINT[key.slot]
                : new Paint(DEFAULT_PAINT[key.slot].texture, color[0], color[1], color[2]);
    }

    private static ResourceLocation texture(String path) {
        return TinkersNewlife.prefix("textures/" + path);
    }

    private static List<Batch> readMesh(ResourceManager manager) throws IOException {
        try (DataInputStream input = new DataInputStream(manager.open(MESH))) {
            if (input.readInt() != 0x544E4C31) throw new IOException("Unexpected staff mesh format");
            int count = input.readUnsignedByte();
            List<Batch> result = new ArrayList<>(count);
            Layer[] layers = Layer.values();
            for (int i = 0; i < count; i++) {
                int slot = input.readUnsignedByte();
                int layer = input.readUnsignedByte();
                int vertices = input.readInt();
                if (slot >= PARTS.length || layer >= layers.length || vertices < 0 || vertices > 100_000 || vertices % 3 != 0) {
                    throw new IOException("Invalid staff mesh batch");
                }
                List<Triangle> triangles = new ArrayList<>(vertices / 3);
                for (int v = 0; v < vertices; v += 3) {
                    Vertex a = readVertex(input), b = readVertex(input), c = readVertex(input);
                    Vector3f normal = new Vector3f(b.x - a.x, b.y - a.y, b.z - a.z)
                            .cross(c.x - a.x, c.y - a.y, c.z - a.z);
                    if (normal.lengthSquared() < 1e-12F) continue;
                    normal.normalize();
                    float shade = layers[layer] == Layer.ROTOR ? 1F
                            : .72F + .28F * Math.max(0, normal.dot(-.49F, .59F, -.64F));
                    triangles.add(new Triangle(a, b, c, normal.x, normal.y, normal.z, shade));
                }
                result.add(new Batch(slot, layers[layer], List.copyOf(triangles)));
            }
            if (input.read() != -1) throw new IOException("Trailing staff mesh data");
            result.sort(Comparator.comparingInt(batch -> batch.layer == Layer.SHELL ? 1 : 0));
            return List.copyOf(result);
        }
    }

    private static Vertex readVertex(DataInputStream input) throws IOException {
        return new Vertex(input.readFloat(), input.readFloat(), input.readFloat(), input.readFloat(), input.readFloat());
    }

    private enum Layer { SOLID, ROTOR, SHELL, ORBIT }
    private record Vertex(float x, float y, float z, float u, float v) {}
    private record Triangle(Vertex a, Vertex b, Vertex c, float nx, float ny, float nz, float shade) {}
    private record Batch(int slot, Layer layer, List<Triangle> triangles) {}
    private record MaterialKey(int slot, String id) {}
    private record Paint(ResourceLocation texture, float red, float green, float blue) {}
}
