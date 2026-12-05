package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.client.handler.StarwellIntro;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mofengbaizhi.tinkersnewlife.client.model.MomoGeoModel;
import com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/** Equipment is synced by vanilla; this layer only attaches it to the animated hand. */
public final class MomoHeldItemLayer extends BlockAndItemGeoLayer<KtuluMomo> {
    private ItemStack introStarfall;
    private ItemStack introOrder;

    public MomoHeldItemLayer(GeoRenderer<KtuluMomo> renderer) { super(renderer); }

    @Override
    protected ItemStack getStackForBone(GeoBone bone, KtuluMomo momo) {
        if (MomoGeoModel.GHOST_PASS) return null;
        double age = StarwellIntro.bossAge(momo, 0);
        if (age >= 0) {
            if ("rightArm".equals(bone.getName()) && age >= StarwellIntro.RIGHT_DRAW) {
                if (introStarfall == null) introStarfall = new ItemStack(ModItems.STARFALL_LAMENT.get());
                return introStarfall;
            }
            if ("leftArm".equals(bone.getName()) && age >= StarwellIntro.LEFT_DRAW) {
                if (introOrder == null) introOrder = new ItemStack(ModItems.AEONIAN_ORDER.get());
                return introOrder;
            }
            return null;
        }
        if (!"rightArm".equals(bone.getName())) return null;
        ItemStack stack = momo.getMainHandItem();
        return stack.isEmpty() ? null : stack;
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, KtuluMomo momo) {
        return "leftArm".equals(bone.getName())
                ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    @Override
    protected void renderStackForBone(PoseStack pose, GeoBone bone, ItemStack stack, KtuluMomo momo,
                                      MultiBufferSource buffers, float partialTick, int light, int overlay) {
        pose.pushPose();
        try {
            // Shoulder-pivot attachment, calibrated visually in game before final art alignment.
            pose.translate(0, -0.625, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            double age = StarwellIntro.bossAge(momo, partialTick);
            int draw = "leftArm".equals(bone.getName()) ? StarwellIntro.LEFT_DRAW : StarwellIntro.RIGHT_DRAW;
            if (age >= draw && age < draw + 5) {
                float scale = (float) Mth.clamp((age - draw) / 5, .08, 1);
                pose.scale(scale, scale, scale);
            }
            super.renderStackForBone(pose, bone, stack, momo, buffers, partialTick, light, overlay);
        } finally {
            pose.popPose();
        }
    }
}
