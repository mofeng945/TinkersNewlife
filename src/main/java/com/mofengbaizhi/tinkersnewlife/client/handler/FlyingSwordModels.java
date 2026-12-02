package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.ContextModel;
import com.mofengbaizhi.tinkersnewlife.client.renderer.BrokenToolModels;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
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
