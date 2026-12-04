package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
import com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge;
import com.mofengbaizhi.tinkersnewlife.util.MeleeRecovery;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SpearLungeInput {
    private SpearLungeInput() {}

    @SubscribeEvent
    public static void onEmptySwing(PlayerInteractEvent.LeftClickEmpty event) {
        var player = event.getEntity();
        var stack = player.getMainHandItem();
        if (stack.getItem() instanceof SpearItem
                && ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(stack), Modifiers.LUNGE.getId()) > 0) {
            TinkersNewlife.CHANNEL.sendToServer(new PacketSpearLunge());
        }
    }
}
