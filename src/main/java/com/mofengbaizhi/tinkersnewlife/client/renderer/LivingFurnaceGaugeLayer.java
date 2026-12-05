package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraftforge.fluids.FluidStack;
import slimeknights.mantle.client.render.FluidCuboid;
import slimeknights.mantle.client.render.FluidRenderer;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

final class LivingFurnaceGaugeLayer extends GeoRenderLayer<LivingFurnace> {
    // Interior of the material_gauge cube, in the model's 16-units-per-block coordinates.
    private static final float BASE = 12.88F;
    private static final float HEIGHT = 7.85F;
    private static final float WALL = 7.45F;
    private PoseStack gaugePose;

    LivingFurnaceGaugeLayer(LivingFurnaceRenderer renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack pose, LivingFurnace furnace, GeoBone bone, RenderType type,
                              MultiBufferSource buffers, VertexConsumer vertices, float partial,
                              int light, int overlay) {
        if (!"material_gauge".equals(bone.getName())) return;
        gaugePose = new PoseStack();
        gaugePose.last().pose().set(pose.last().pose());
        gaugePose.last().normal().set(pose.last().normal());
    }

    void reset() { gaugePose = null; }

    void draw(LivingFurnace furnace, MultiBufferSource buffers, int light) {
        PoseStack pose = gaugePose;
        gaugePose = null;
        if (pose == null) return;
        pose.translate(-WALL / 16F, BASE / 16F, -WALL / 16F);
        var view = furnace.view();
        var fluids = view.getList("Fluids", 10);
        int capacity = LivingFurnace.capacity(view);
        int total = 0;
        for (int i = 0; i < fluids.size() && total < capacity; i++) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(fluids.getCompound(i));
            if (fluid.isEmpty()) continue;
            float bottom = HEIGHT * total / capacity;
            total += Math.min(fluid.getAmount(), capacity - total);
            float top = Math.max(bottom + .015F, HEIGHT * total / capacity);
            var layer = FluidCuboid.builder().from(0, bottom, 0).to(WALL * 2, top, WALL * 2)
                    .face(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP).build();
            FluidRenderer.renderScaledCuboid(pose, buffers, layer, fluid, 0F, fluid.getAmount(), light, false);
        }
    }
}
