package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.ContextModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Registers the new paper and the five independently movable sword layers. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CultivationManualModels {
    private static final ResourceLocation ICON = TinkersNewlife.prefix("item/ancient_cultivation_cyan_silhouette_icon");
    private static final ResourceLocation HELD = TinkersNewlife.prefix("item/ancient_cultivation_cyan_silhouette_held");
    public static final List<ResourceLocation> PARTS = List.of(
            TinkersNewlife.prefix("item/study/cultivation_blade1"),
            TinkersNewlife.prefix("item/study/cultivation_blade2"),
            TinkersNewlife.prefix("item/study/cultivation_tough_handle1"),
            TinkersNewlife.prefix("item/study/cultivation_tough_handle2"),
            TinkersNewlife.prefix("item/study/cultivation_tool_handle"));

    private CultivationManualModels() {}

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(ICON);
        event.register(HELD);
        PARTS.forEach(event::register);
    }

    @SubscribeEvent
    public static void replaceInventoryModel(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var icon = models.get(ICON);
        var held = models.get(HELD);
        if (icon == null || held == null) {
            throw new IllegalStateException("Cultivation paper models were not baked");
        }
        var replacement = new ContextModel(icon, held);
        models.put(new ModelResourceLocation(TinkersNewlife.prefix("ancient_cultivation_page"), "inventory"), replacement);
        models.computeIfPresent(TinkersNewlife.prefix("item/ancient_cultivation_page"), (key, model) -> replacement);
    }
}
