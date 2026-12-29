package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class CodexInput {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scrollBook(InputEvent.MouseScrollingEvent event) {
        if (IntegrationLoader.isIronSpells() && CodexDisplay.turn(event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void scrollTable(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof ScrollableSpells table && table.tnl$scrollSpells(event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }
}
