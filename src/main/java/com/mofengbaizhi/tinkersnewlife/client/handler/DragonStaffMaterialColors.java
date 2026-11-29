package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfo;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfoLoader;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DragonStaffMaterialColors {
    private DragonStaffMaterialColors() {}

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> {
            if (index < 0 || index >= 3 || stack.getTag() == null) return -1;
            var tool = ToolHelper.getToolStack(stack);
            if (tool == null || index >= tool.getMaterials().size()) return -1;
            return MaterialRenderInfoLoader.INSTANCE.getRenderInfo(tool.getMaterial(index).getVariant())
                    .map(MaterialRenderInfo::vertexColor).orElse(-1);
        }, ModItems.DRAGON_STAFF.get());
    }
}
