package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.fluids.FluidStack;

public final class LivingFurnaceScreen extends AbstractContainerScreen<LivingFurnaceMenu> {
    private int scroll;

    public LivingFurnaceScreen(LivingFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 179;
        inventoryLabelY = 85;
    }

    private ListTag fluids() {
        return menu.furnace == null ? new ListTag() : menu.furnace.view().getList("Fluids", 10);
    }

    @Override protected void renderBg(GuiGraphics gui, float partial, int x, int y) {
        gui.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF3B302B);
        for (var slot : menu.slots) {
            int sx = leftPos + slot.x;
            int sy = topPos + slot.y;
            gui.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF201A18);
        }
        if (menu.furnace == null) return;
        var view = menu.furnace.view();
        ListTag fluids = fluids();
        scroll = Math.min(scroll, Math.max(0, fluids.size() - 4));
        int total = 0;
        for (int i = 0; i < fluids.size(); i++) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(fluids.getCompound(i));
            total += fluid.getAmount();
            if (i < scroll || i >= scroll + 4) continue;
            int rowY = topPos + 28 + (i - scroll) * 12;
            gui.fill(leftPos + 60, rowY, leftPos + 168, rowY + 11, i == 0 ? 0xFF79503A : 0xFF49372F);
            String label = fluid.getDisplayName().getString() + " " + fluid.getAmount();
            gui.drawString(font, font.plainSubstrByWidth(label, 104), leftPos + 62, rowY + 1, 0xFFF2DFD0);
        }
        int heatWidth = menu.heatPercent() * 30 / 100;
        gui.fill(leftPos + 24, topPos + 55, leftPos + 54, topPos + 58, 0xFF201A18);
        if (heatWidth > 0) gui.fill(leftPos + 24, topPos + 55, leftPos + 24 + heatWidth, topPos + 58, 0xFFDA8450);
        gui.drawString(font, LivingFurnace.temperature(view) + " C", leftPos + 8, topPos + 63, 0xFFF2DFD0);
        gui.drawString(font, total + "/" + LivingFurnace.capacity(view) + " mB", leftPos + 60, topPos + 77, 0xFFF2DFD0);
    }

    @Override protected void renderLabels(GuiGraphics gui, int x, int y) {
        gui.drawString(font, title, titleLabelX, titleLabelY, 0xFFF2DFD0, false);
        gui.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFF2DFD0, false);
    }

    @Override public void render(GuiGraphics gui, int x, int y, float partial) {
        renderBackground(gui);
        super.render(gui, x, y, partial);
        renderTooltip(gui, x, y);
    }

    @Override public boolean mouseScrolled(double x, double y, double delta) {
        if (x >= leftPos + 60 && x < leftPos + 168 && y >= topPos + 28 && y < topPos + 76) {
            scroll = Math.max(0, Math.min(Math.max(0, fluids().size() - 4), scroll + (delta > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && x >= leftPos + 60 && x < leftPos + 168 && y >= topPos + 28 && y < topPos + 76) {
            int index = scroll + (int) (y - topPos - 28) / 12;
            if (index < fluids().size() && minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
}
