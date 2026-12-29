package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.client.hud.CurseHudRenderer;
import com.mofengbaizhi.tinkersnewlife.client.hud.CurseHudConfig;
import com.mofengbaizhi.starall_lib.api.client.BookLayout;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 咒术 HUD 位置调整界面：<b>拖动进度条</b>即可改位置（滚轮调宽度），关闭时自动写入配置。
 *
 * <p>背景只压一层半透明黑，不画模糊背景，方便对着实际游戏画面调位置；界面不暂停世界
 * （{@link #isPauseScreen()} = false），因为 HUD 要在正常游戏状态下才看得到真实效果。
 */
public class CurseHudEditScreen extends Screen {

    private int hudX;
    private int hudY;
    private int hudW;

    /** 星象仪信息块（可独立拖动 ✓ 用户口径 ✓） */
    private int planetX;
    private int planetY;

    private static final List<ResourceLocation> SPELL_PREVIEW = List.of("blizzard", "chain_lightning", "black_hole",
            "fireball", "angel_wing", "acid_orb", "blood_slash").stream()
            .map(name -> ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "textures/gui/spell_icons/" + name + ".png"))
            .toList();
    private final boolean showSpells = IntegrationLoader.isIronSpells();
    private int spellX;
    private int spellY;
    private boolean dragging = false;
    private int dragTarget = 0;
    private double grabOffsetX;
    private double grabOffsetY;

    public CurseHudEditScreen() {
        super(Component.translatable("screen.tinkersnewlife.curse_hud.title"));
        this.hudX = CurseHudConfig.getX();
        this.spellX = CurseHudConfig.spellX;
        this.spellY = CurseHudConfig.spellY;
        this.hudY = CurseHudConfig.y;
        this.hudW = CurseHudConfig.width;
        this.planetX = CurseHudConfig.planetariumX;
        this.planetY = CurseHudConfig.planetariumY;
        this.conscienceHud = CurseHudConfig.conscienceHud;
    }

    /** §818 「心」的 HUD 显示开关（本界面里自由开关 ✓ 关闭界面时写进配置 ✓） */
    private boolean conscienceHud;

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(net.minecraft.client.gui.components.Button
                .builder(conscienceLabel(), btn -> {
                    conscienceHud = !conscienceHud;
                    btn.setMessage(conscienceLabel());
                })
                .bounds(this.width / 2 - 110, 54, 220, 20)
                .build());
        // §1305 头衔设置入口
        this.addRenderableWidget(net.minecraft.client.gui.components.Button
                .builder(net.minecraft.network.chat.Component.translatable("screen.tinkersnewlife.titles"),
                        b -> this.minecraft.setScreen(new com.mofengbaizhi.tinkersnewlife.client.hud.TitlesSelectScreen(this)))
                .bounds(6, this.height - 26, 140, 20).build());
    }

    private Component conscienceLabel() {
        return Component.translatable(conscienceHud
                ? "screen.tinkersnewlife.curse_hud.conscience_on"
                : "screen.tinkersnewlife.curse_hud.conscience_off");
    }

    public int getEditX() { return hudX; }
    public int getEditY() { return hudY; }
    public int getEditWidth() { return hudW; }

    /** 星象仪块在编辑界面里的实时位置（渲染器读它 ✓ 与咒力条同一套规矩 ✓） */
    public int getPlanetariumX() { return planetX; }
    public int getPlanetariumY() { return planetY; }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 不画模糊/暗化背景，直接看游戏画面 */
    @Override
    public void renderBackground(GuiGraphics graphics) {
        graphics.fill(0, 0, this.width, this.height, 0x55000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);

        // 顶部说明
        Component title = Component.translatable("screen.tinkersnewlife.curse_hud.title");
        graphics.drawCenteredString(this.font, title, this.width / 2, 12, 0xFFFFFF);
        Component hint = Component.translatable("hud.tinkersnewlife.curse_hud.hint");
        graphics.drawCenteredString(this.font, hint, this.width / 2, 26, 0xA0E8FF);
        Component pos = Component.literal("x=" + hudX + "  y=" + hudY + "  w=" + hudW);
        graphics.drawCenteredString(this.font, pos, this.width / 2, 40, 0x9A9A9A);

        // 预览（与实际 HUD 同一套绘制代码）+ 可拖动虚框
        int h = CurseHudRenderer.totalHeight();
        CurseHudRenderer.drawBar(graphics, this.font, hudX, hudY, hudW);
        CurseHudRenderer.drawEditFrame(graphics, hudX, hudY, hudW, h);
        CurseHudRenderer.drawPreviewExtraLines(graphics, this.font, hudX, hudY);

        // ⭐ 星象仪块：编辑界面里**永远预览**（哪怕没佩戴 ✓ 不然没法调位置 ✗）
        com.mofengbaizhi.tinkersnewlife.client.hud.PlanetariumHud.drawBox(graphics, this.font, planetX, planetY);
        com.mofengbaizhi.tinkersnewlife.client.hud.PlanetariumHud.drawEditFrame(graphics, planetX, planetY);

        if (showSpells) {
            int centerX = CurseHudConfig.spellCenterX(spellX, width);
            int centerY = CurseHudConfig.spellCenterY(spellY, height);
            BookLayout.cardsAt(graphics, centerX, centerY, 3, SPELL_PREVIEW.size(), SPELL_PREVIEW::get);
            graphics.renderOutline(centerX - 19, centerY - 68, 38, 136, 0xffa0e8ff);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int centerX = CurseHudConfig.spellCenterX(spellX, width);
            int centerY = CurseHudConfig.spellCenterY(spellY, height);
            if (showSpells && Math.abs(mouseX - centerX) <= 19 && Math.abs(mouseY - centerY) <= 68
                    && getChildAt(mouseX, mouseY).isEmpty()) {
                dragging = true;
                dragTarget = 2;
                grabOffsetX = mouseX - centerX;
                grabOffsetY = mouseY - centerY;
                return true;
            }
            // 先判星象仪（它在下面、可能压在咒力条框外 ✓ 两块互不重叠时这里就是精确命中 ✓）
            if (com.mofengbaizhi.tinkersnewlife.client.hud.PlanetariumHud.inside(planetX, planetY, mouseX, mouseY)) {
                dragging = true;
                dragTarget = 1;
                grabOffsetX = mouseX - planetX;
                grabOffsetY = mouseY - planetY;
                return true;
            }
            if (inside(mouseX, mouseY)) {
                dragging = true;
                dragTarget = 0;
                grabOffsetX = mouseX - hudX;
                grabOffsetY = mouseY - hudY;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && button == 0) {
            if (dragTarget == 2) {
                spellX = CurseHudConfig.spellCenterX(Math.max(0, (int) Math.round(mouseX - grabOffsetX)), width);
                spellY = CurseHudConfig.spellCenterY(Math.max(0, (int) Math.round(mouseY - grabOffsetY)), height);
            } else if (dragTarget == 1) {
                planetX = clampX((int) Math.round(mouseX - grabOffsetX));
                planetY = clampY((int) Math.round(mouseY - grabOffsetY));
            } else {
                hudX = clampX((int) Math.round(mouseX - grabOffsetX));
                hudY = clampY((int) Math.round(mouseY - grabOffsetY));
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        hudW = (int) Mth.clamp(hudW + delta * 8, 40, 600);
        return true;
    }

    /** 关闭即保存 */
    @Override
    public void onClose() {
        CurseHudConfig.x = hudX;
        CurseHudConfig.y = hudY;
        CurseHudConfig.width = hudW;
        CurseHudConfig.planetariumX = planetX;
        CurseHudConfig.planetariumY = planetY;
        CurseHudConfig.spellX = spellX;
        CurseHudConfig.spellY = spellY;
        CurseHudConfig.conscienceHud = conscienceHud;   // §818 心的 HUD 开关 ✓
        CurseHudConfig.save();
        super.onClose();
    }

    private boolean inside(double mouseX, double mouseY) {
        int h = Math.max(CurseHudRenderer.BAR_H, CurseHudRenderer.totalHeight());
        return mouseX >= hudX - 3 && mouseX <= hudX + hudW + 3
                && mouseY >= hudY - 3 && mouseY <= hudY + h + 3;
    }

    private int clampX(int v) {
        return (int) Mth.clamp(v, -hudW + 8, this.width - 8);
    }

    private int clampY(int v) {
        return (int) Mth.clamp(v, 0, this.height - CurseHudRenderer.BAR_H);
    }
}
