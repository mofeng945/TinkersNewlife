package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.util.Mth;

public final class LivingFurnaceRenderer extends GeoEntityRenderer<LivingFurnace> {
    private static final ResourceLocation MODEL = new ResourceLocation("tinkersnewlife", "geo/living_furnace.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation("tinkersnewlife", "textures/entity/living_furnace.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation("tinkersnewlife", "animations/living_furnace.animation.json");

    public LivingFurnaceRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(LivingFurnace entity) { return MODEL; }
            @Override public ResourceLocation getTextureResource(LivingFurnace entity) { return TEXTURE; }
            @Override public ResourceLocation getAnimationResource(LivingFurnace entity) { return ANIMATION; }
        });
        shadowRadius = .42F;
    }

    @Override public void render(LivingFurnace furnace, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        double now = furnace.level().getGameTime() + partial;
        long start = furnace.isDeparting() ? furnace.departure() : furnace.arrival();
        float transition = start < 0 ? 1F
                : Mth.clamp((float) (now - start) / LivingFurnace.TRANSITION_TICKS, 0F, 1F);
        if (transition < 1F) drawSummoningCircle(pose, buffers, now, transition, furnace.isDeparting());

        float emerge = transition * transition * (3F - 2F * transition);
        float visible = furnace.isDeparting() ? 1F - emerge : emerge;
        pose.pushPose();
        try {
            pose.translate(0, (visible - 1F) * 2.2F, 0);
            super.render(furnace, yaw, partial, pose, buffers, light);
        } finally {
            pose.popPose();
        }

        var pour = furnace.pourView();
        double pourAge = now - furnace.pourStart();
        if (pour.getBoolean("Released") && pourAge < 22) {
            var origin = furnace.getPosition(partial);
            var target = Vec3.atBottomCenterOf(BlockPos.of(pour.getLong("Target"))).add(0, .24, 0);
            Vec3 planar = new Vec3(target.x - origin.x, 0, target.z - origin.z);
            Vec3 heading = planar.normalize();
            Vec3 startPoint = heading.scale(.49).add(0, furnace.isSitting() ? .28 : .47, 0);
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(pour.getCompound("Fluid"));
            if (!fluid.isEmpty()) {
                int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
                drawPourStream(pose, buffers, startPoint, target.subtract(origin), heading, color, pourAge);
            }
        }
    }

    private static void drawPourStream(PoseStack pose, MultiBufferSource buffers, Vec3 start, Vec3 end,
                                       Vec3 heading, int color, double age) {
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        var matrix = pose.last().pose();
        Vec3 right = new Vec3(-heading.z, 0, heading.x);
        double front = Mth.clamp((age - 10) / 3, 0, 1);
        double tail = Mth.clamp((age - 18) / 4, 0, 1);
        for (int i = 0; i < 12; i++) {
            double a = Mth.lerp(i / 12D, tail, front);
            double b = Mth.lerp((i + 1) / 12D, tail, front);
            if (a >= b) continue;
            Vec3 from = start.lerp(end, a).add(0, .25 * Math.sin(Math.PI * a), 0);
            Vec3 to = start.lerp(end, b).add(0, .25 * Math.sin(Math.PI * b), 0);
            Vec3 width = right.scale(.047 + .014 * Math.sin(age * .65 - i * 1.2));
            for (Vec3 offset : new Vec3[] {width, new Vec3(0, .045, 0)}) {
                Vec3 p = from.add(offset), q = from.subtract(offset);
                Vec3 r = to.subtract(offset), t = to.add(offset);
                for (Vec3 point : new Vec3[] {p, q, r, t, t, r, q, p}) {
                    out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                            .color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).endVertex();
                }
            }
        }
    }

    private static void drawSummoningCircle(PoseStack pose, MultiBufferSource buffers, double time,
                                            float progress, boolean departing) {
        float edge = Mth.clamp(Math.min(progress * 9F, (1F - progress) * 6F), 0F, 1F);
        float radius = .82F + (departing ? -progress : progress) * .12F;
        float alpha = .95F * edge;
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        var transform = pose.last();
        double angle = time * (departing ? -.12 : .12);
        for (int i = 0; i < 36; i++) {
            line(lines, transform, angle + i * Math.PI / 18, angle + (i + 1) * Math.PI / 18, radius, alpha);
        }
        for (int triangle = 0; triangle < 2; triangle++) {
            double offset = angle + triangle * Math.PI / 3;
            for (int i = 0; i < 3; i++) {
                line(lines, transform, offset + i * 2 * Math.PI / 3, offset + (i + 1) * 2 * Math.PI / 3,
                        radius * .93F, alpha);
            }
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose transform, double from, double to,
                             float radius, float alpha) {
        float x1 = (float) Math.cos(from) * radius;
        float z1 = (float) Math.sin(from) * radius;
        float x2 = (float) Math.cos(to) * radius;
        float z2 = (float) Math.sin(to) * radius;
        float length = Mth.sqrt((x2 - x1) * (x2 - x1) + (z2 - z1) * (z2 - z1));
        float nx = (x2 - x1) / length;
        float nz = (z2 - z1) / length;
        lines.vertex(transform.pose(), x1, .035F, z1).color(1F, .62F, .30F, alpha)
                .normal(transform.normal(), nx, 0F, nz).endVertex();
        lines.vertex(transform.pose(), x2, .035F, z2).color(1F, .62F, .30F, alpha)
                .normal(transform.normal(), nx, 0F, nz).endVertex();
    }

}
