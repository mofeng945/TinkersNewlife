package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.starall_lib.api.client.HeldBook;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class CodexInput {
    private static boolean disabled;

    public static boolean reading(net.minecraft.world.entity.LivingEntity entity) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        return !disabled && entity == minecraft.player && !minecraft.options.getCameraType().isFirstPerson()
                && !entity.isSpectator() && !entity.isInvisible() && IntegrationLoader.isIronSpells() && CodexDisplay.ownsWheel();
    }

    public static void poseArm(net.minecraft.world.entity.LivingEntity entity, net.minecraft.client.model.HumanoidModel<?> model) {
        if (reading(entity)) CodexDisplay.BOOK.poseArm(model, entity.getMainArm());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void overlay(RenderGuiOverlayEvent.Pre event) {
        if (disabled || !IntegrationLoader.isIronSpells() || !event.getOverlay().id().getNamespace().equals("irons_spellbooks")) return;
        try {
            CodexDisplay.renderOverlay(event);
        } catch (RuntimeException | LinkageError failure) {
            disabled = true;
            TinkersNewlife.LOGGER.warn("Spell overlay integration disabled for this session", failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHand(RenderHandEvent event) {
        if (!disabled && IntegrationLoader.isIronSpells()) HeldBook.hideMainHand(event, CodexDisplay.ownsWheel());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scrollBook(InputEvent.MouseScrollingEvent event) {
        if (!disabled && IntegrationLoader.isIronSpells() && CodexDisplay.turn(event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void scrollTable(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof ScrollableSpells table && table.tnl$scrollSpells(event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }
}
