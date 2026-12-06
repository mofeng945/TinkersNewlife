package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeContraption;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

public final class SlimeContraptionRenderer extends GeoEntityRenderer<SlimeContraption> {
    private static final ResourceLocation MODEL = new ResourceLocation("tinkersnewlife", "geo/slime_contraption.geo.json");
    private static final ResourceLocation ATLAS = new ResourceLocation("tinkersnewlife", "textures/entity/slime_contraption_clear.png");
    private static final ResourceLocation MOTION = new ResourceLocation("tinkersnewlife", "animations/slime_contraption.animation.json");

    @Override
    public void render(SlimeContraption entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!entity.isInvisible()) super.render(entity, yaw, partial, pose, buffers, light);
    }

    public SlimeContraptionRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(SlimeContraption entity) { return MODEL; }
            @Override public ResourceLocation getTextureResource(SlimeContraption entity) { return ATLAS; }
            @Override public ResourceLocation getAnimationResource(SlimeContraption entity) { return MOTION; }
            @Override public RenderType getRenderType(SlimeContraption entity, ResourceLocation texture) {
                return RenderType.entityTranslucentCull(texture);
            }
            @Override public void setCustomAnimations(SlimeContraption entity, long id, AnimationState<SlimeContraption> state) {
                super.setCustomAnimations(entity, id, state);
                var yaw = getAnimationProcessor().getBone("turret_yaw");
                var pitch = getAnimationProcessor().getBone("slime_pitch");
                // GeckoLib mirrors model X and applies a 180-degree body yaw offset.
                // The baked face points along -Z; positive bone X raises that face.
                if (yaw != null) yaw.setRotY((float) Math.toRadians(entity.yBodyRot - entity.aimYaw()));
                if (pitch != null) pitch.setRotX((float) Math.toRadians(-entity.aimPitch()));
            }
        });
        shadowRadius = .34F;
        addRenderLayer(new BlockAndItemGeoLayer<>(this) {
            @Override protected ItemStack getStackForBone(GeoBone bone, SlimeContraption slime) {
                return bone.getName().equals("equipment_mount") && !slime.displayTool().isEmpty() ? slime.displayTool() : null;
            }
            @Override protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, SlimeContraption slime) {
                return ItemDisplayContext.NONE;
            }
            @Override protected void renderStackForBone(PoseStack pose, GeoBone bone, ItemStack stack, SlimeContraption slime,
                    MultiBufferSource buffers, float partial, int light, int overlay) {
                pose.pushPose();
                pose.translate(0, .24, 0);
                pose.scale(.62F, .62F, .62F);
                boolean crossbow = stack.getItem() instanceof ModifiableCrossbowItem;
                pose.mulPose(Axis.YP.rotationDegrees(crossbow ? -90 : 90));
                if (SlimeContraption.ranged(stack) && !crossbow) {
                    pose.mulPose(Axis.ZP.rotationDegrees(-45));
                }
                super.renderStackForBone(pose, bone, stack, slime, buffers, partial, light, overlay);
                pose.popPose();
            }
        });
    }
}
