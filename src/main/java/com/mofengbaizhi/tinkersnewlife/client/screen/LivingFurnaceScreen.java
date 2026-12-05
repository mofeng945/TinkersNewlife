package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;

public final class LivingFurnaceScreen extends HeatingStructureScreen {
    private final LivingFurnaceMenu furnaceMenu;

    public LivingFurnaceScreen(LivingFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        furnaceMenu = menu;
    }

    @Override protected void containerTick() {
        furnaceMenu.refreshClientTank();
        super.containerTick();
    }
}
