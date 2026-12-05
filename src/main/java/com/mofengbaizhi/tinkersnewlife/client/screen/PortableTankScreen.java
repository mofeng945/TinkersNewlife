package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.module.GuiSmelteryTank;

public final class PortableTankScreen extends AbstractContainerScreen<PortableTankMenu> {
    private final GuiSmelteryTank tank;

    public PortableTankScreen(PortableTankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 220;
        inventoryLabelY = 126;
        tank = new GuiSmelteryTank(this, menu.fluidTank(), 8, 16, 106, 106,
                new ResourceLocation("tconstruct", "smeltery"));
    }

    @Override protected void renderBg(GuiGraphics gui, float partial, int x, int y) {
        var texture = HeatingStructureScreen.BACKGROUND;
        gui.blit(texture, leftPos, topPos, 0, 0, 146, imageHeight);
        gui.blit(texture, leftPos + 146, topPos + 124, 146, 124, 30, imageHeight - 124);
        gui.blit(texture, leftPos + 146, topPos, 146, 124, 30, 8);
        gui.fill(leftPos + 146, topPos + 8, leftPos + 176, topPos + 124, 0xFFC6C6C6);
        tank.renderFluids(gui.pose());
    }

    @Override protected void renderLabels(GuiGraphics gui, int x, int y) {
        super.renderLabels(gui, x, y);
        gui.blit(HeatingStructureScreen.BACKGROUND, 8, 16, 176, 0, 80, 106);
        if (menu.getBucketContainer().getItem(0).isEmpty()) {
            gui.blit(HeatingStructureScreen.BACKGROUND, 125, 46, 224, 186, 16, 16);
        }
        int wasteX = PortableTankMenu.WASTE_X;
        int wasteY = PortableTankMenu.WASTE_Y;
        gui.blit(HeatingStructureScreen.BACKGROUND, wasteX - 1, wasteY - 1, 124, 45, 18, 18);
        gui.drawCenteredString(font, Component.translatable("gui.tinkersnewlife.portable_tank.waste"),
                wasteX + 8, wasteY + 22, 0x404040);
        int modeU = switch (menu.getTransferDirection()) {
            case EMPTY_ITEM -> 192;
            case FILL_ITEM -> 208;
            default -> 176;
        };
        gui.blit(HeatingStructureScreen.BACKGROUND, 125, 70, modeU, 186, 16, 16);
        tank.renderHighlight(gui, x, y);
    }

    @Override public void render(GuiGraphics gui, int x, int y, float partial) {
        renderBackground(gui);
        super.render(gui, x, y, partial);
        renderTooltip(gui, x, y);
        tank.drawTooltip(gui, x, y);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int localX = (int) x - leftPos;
        int localY = (int) y - topPos;
        if (button == 0 && localX >= 124 && localX < 142 && localY >= 69 && localY < 87
                && menu.clickMenuButton(minecraft.player, 0)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            return true;
        }
        if (button == 0 && tank.withinTank((int)x - leftPos, (int)y - topPos)) {
            int id = tank.getFluidClicked((int)x - leftPos, (int)y - topPos) + 4;
            if (menu.clickMenuButton(minecraft.player, id)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
}
