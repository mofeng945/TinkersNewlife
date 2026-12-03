package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.ContextModel;
import com.mofengbaizhi.tinkersnewlife.client.renderer.BrokenToolModels;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Material-aware 16px display models, with a dedicated original-model entry point for riding. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FlyingSwordModels {
    private static final ModelResourceLocation ITEM = new ModelResourceLocation(TinkersNewlife.prefix("flying_sword"), "inventory");
    private static final ResourceLocation COMPACT = TinkersNewlife.prefix("item/flying_sword_compact16");
    private static final ResourceLocation COMPACT_BROKEN = TinkersNewlife.prefix("item/flying_sword_compact16_broken");
    private static BakedModel ridingModel;

    private FlyingSwordModels() {}

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(COMPACT);
        event.register(COMPACT_BROKEN);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bake(ModelEvent.ModifyBakingResult event) {
        com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow.clearModels();
        com.mofengbaizhi.tinkersnewlife.client.tooltip.FlyingSwordTooltipRenderer.clearModels();
        var models = event.getModels();
        // BrokenToolModels has already wrapped this model at NORMAL priority.
        ridingModel = models.get(ITEM);
        var compact = models.get(COMPACT);
        var broken = models.get(COMPACT_BROKEN);
        if (ridingModel == null || compact == null || broken == null) {
            TinkersNewlife.LOGGER.error("[飞剑模型] Missing original or compact16 model");
            return;
        }
        models.put(ITEM, new ContextModel(BrokenToolModels.withBrokenModel(compact, broken), ridingModel));
    }

    public static void renderRiding(ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                                    int light, int overlay, Level level, int seed) {
        var renderer = Minecraft.getInstance().getItemRenderer();
        renderer.render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, overlay,
                resolveRidingModel(stack, level, seed));
    }

    public static void renderPhantom(ItemStack stack, ItemStack appearance, PoseStack pose,
                                     MultiBufferSource buffers, int light, Level level) {
        renderTranslucent(stack, appearance.isEmpty() ? stack : appearance, pose, buffers, light, level, .68f, true);
    }

    public static void renderAfterimage(ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                                        int light, Level level, float opacity) {
        renderTranslucent(stack, stack, pose, buffers, light, level, opacity, false);
    }

    private static void renderTranslucent(ItemStack stack, ItemStack appearance, PoseStack pose, MultiBufferSource buffers,
                                          int light, Level level, float opacity, boolean effects) {
        pose.pushPose();
        try {
            var renderer = Minecraft.getInstance().getItemRenderer();
            var model = appearance.getItem() instanceof com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem
                    ? resolveRidingModel(appearance, level, 0) : renderer.getModel(appearance, level, null, 0);
            if (model.isCustomRenderer()) {
                renderer.renderStatic(appearance, ItemDisplayContext.NONE, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
                return;
            }
            model = model.applyTransform(ItemDisplayContext.NONE, pose, false);
            pose.translate(-.5, -.5, -.5);
            var translucent = buffers.getBuffer(net.minecraft.client.renderer.Sheets.translucentItemSheet());
            var ghost = new net.minecraftforge.client.model.pipeline.VertexConsumerWrapper(translucent) {
                @Override public com.mojang.blaze3d.vertex.VertexConsumer color(int r, int g, int b, int a) {
                    return super.color(r, g, b, Math.round(a * opacity));
                }
            };
            for (var part : model.getRenderPasses(stack, true)) {
                renderer.renderModelLists(part, appearance, light,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, ghost);
            }
            if (effects) com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordEdgeFlow.enqueue(stack,
                    ItemDisplayContext.NONE, model, pose, buffers);
        } finally {
            pose.popPose();
        }
    }

    public static BakedModel heldPreviewModel(ItemStack stack) {
        var model = resolveRidingModel(stack, Minecraft.getInstance().level, 0);
        // Select the held material geometry without importing the camera's hand placement.
        return model.applyTransform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, new PoseStack(), false);
    }

    private static BakedModel resolveRidingModel(ItemStack stack, Level level, int seed) {
        var model = ridingModel;
        if (model == null) model = Minecraft.getInstance().getModelManager().getMissingModel();
        var resolved = model.getOverrides().resolve(model, stack, level instanceof ClientLevel client ? client : null, null, seed);
        return resolved != null ? resolved : model;
    }
}
