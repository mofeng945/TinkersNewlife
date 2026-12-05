package com.mofengbaizhi.tinkersnewlife.content.menu;

import com.mofengbaizhi.tinkersnewlife.content.ModMenus;
import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

public final class LivingFurnaceMenu extends AbstractContainerMenu {
    public final LivingFurnace furnace;
    private final DataSlot heat = DataSlot.standalone();

    public LivingFurnaceMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, inventory.player.level().getEntity(data.readVarInt()) instanceof LivingFurnace entity ? entity : null);
    }

    public LivingFurnaceMenu(int id, Inventory inventory, LivingFurnace furnace) {
        super(ModMenus.LIVING_FURNACE.get(), id);
        this.furnace = furnace;
        addDataSlot(heat);
        addSlot(new Slot(furnace != null && !inventory.player.level().isClientSide ? furnace.input : new SimpleContainer(1),
                0, 31, 35) {
            @Override public void setChanged() {
                super.setChanged();
                if (furnace != null && !furnace.level().isClientSide) furnace.resetHeating();
            }
        });
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 9; x++) addSlot(new Slot(inventory, x + y * 9 + 9, 8 + x * 18, 97 + y * 18));
        }
        for (int x = 0; x < 9; x++) addSlot(new Slot(inventory, x, 8 + x * 18, 155));
    }

    public int heatPercent() { return heat.get(); }

    @Override public void broadcastChanges() {
        if (furnace != null && !furnace.level().isClientSide) heat.set(furnace.heatPercent());
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return player.level().isClientSide || furnace != null && furnace.isAlive() && !furnace.isDeparting() && furnace.ownedBy(player)
                && player.distanceToSqr(furnace) <= 64;
    }

    @Override public boolean clickMenuButton(Player player, int index) {
        if (!stillValid(player) || furnace == null || index < 0) return false;
        if (!player.level().isClientSide) furnace.moveToBottom(index);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        if (!(index == 0 ? moveItemStackTo(stack, 1, slots.size(), true)
                : moveItemStackTo(stack, 0, 1, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
