package com.mofengbaizhi.tinkersnewlife.content.menu;

import com.mofengbaizhi.tinkersnewlife.content.ModMenus;
import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import slimeknights.tconstruct.smeltery.menu.HeatingStructureContainerMenu;

public final class LivingFurnaceMenu extends HeatingStructureContainerMenu {
    private final LivingFurnace furnace;
    private final LivingFurnaceControllerView controller;

    public LivingFurnaceMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, inventory.player.level().getEntity(data.readVarInt()) instanceof LivingFurnace entity ? entity : null, data.readVarInt());
    }

    public LivingFurnaceMenu(int id, Inventory inventory, LivingFurnace furnace) {
        this(id, inventory, furnace, furnace.input.getContainerSize());
    }

    private LivingFurnaceMenu(int id, Inventory inventory, LivingFurnace furnace, int slots) {
        this(id, inventory, furnace, new LivingFurnaceControllerView(inventory.player.level(), furnace, slots));
    }

    private LivingFurnaceMenu(int id, Inventory inventory, LivingFurnace furnace, LivingFurnaceControllerView controller) {
        super(id, inventory, controller);
        this.furnace = furnace;
        this.controller = controller;
    }

    @Override public MenuType<?> getType() {
        return ModMenus.LIVING_FURNACE.get();
    }

    @Override public boolean stillValid(Player player) {
        return furnace != null && furnace.level() == player.level() && furnace.isAlive() && !furnace.isDeparting()
                && player.distanceToSqr(furnace) <= 64 && (player.level().isClientSide || furnace.ownedBy(player));
    }

    @Override public void broadcastChanges() {
        controller.refreshTank();
        if (furnace != null && !furnace.level().isClientSide) controller.refreshHeat();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        return button != 1 && button != 2 && stillValid(player) && super.clickMenuButton(player, button);
    }

    @Override public void removed(Player player) {
        super.removed(player);
        controller.closeView();
    }

    public void refreshClientTank() {
        controller.refreshTank();
    }
}
