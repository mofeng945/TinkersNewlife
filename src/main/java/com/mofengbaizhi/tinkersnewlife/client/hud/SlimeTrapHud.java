package com.mofengbaizhi.tinkersnewlife.client.hud;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import com.mofengbaizhi.tinkersnewlife.network.SlimeTrapStruggle;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SlimeTrapHud {
    private static final ResourceLocation BARS = new ResourceLocation("minecraft", "textures/gui/bars.png");
    private static boolean wasDown;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        boolean down = mc.options.keyShift.isDown();
        if (down && !wasDown && mc.screen == null && mc.player != null
                && mc.player.getVehicle() instanceof SlimeTrap trap) {
            TinkersNewlife.CHANNEL.sendToServer(new SlimeTrapStruggle(trap.getId()));
        }
        wasDown = down;
    }

    public static void render(ForgeGui gui, net.minecraft.client.gui.GuiGraphics graphics, float partial, int width, int height) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof SlimeTrap trap) || !trap.sprung()) return;
        int x = width / 2 - 91;
        int y = height / 2 + 18;
        graphics.blit(BARS, x, y, 0, 30, 182, 5);
        graphics.blit(BARS, x, y, 0, 35, Math.round(182 * trap.progress()), 5);
        graphics.drawCenteredString(mc.font, Component.translatable("gui.tinkersnewlife.slime_trap.struggle",
                mc.options.keyShift.getTranslatedKeyMessage()), width / 2, y - 12, 0xFFFFFF);
    }
}
