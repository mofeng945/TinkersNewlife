package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.hud.CurseHudConfig;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.gui.overlays.SpellBarOverlay;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import com.mofengbaizhi.starall_lib.api.client.HeldBook;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import com.mofengbaizhi.starall_lib.api.client.BookLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.stream.Collectors;

public final class CodexDisplay {
    private static final ResourceLocation SPREAD = TinkersNewlife.prefix("textures/gui/tnl_codex/spread.png");
    private static final ResourceLocation COVER = TinkersNewlife.prefix("textures/gui/tnl_codex/cover.png");
    private static final BookLayout.CardSlider CARDS = new BookLayout.CardSlider();
    static final HeldBook BOOK = new HeldBook(SPREAD, COVER);

    private CodexDisplay() {}

    private static boolean showing;

    public static void renderOverlay(RenderGuiOverlayEvent.Pre event) {
        var overlay = event.getOverlay().overlay();
        if (event.isCanceled()) {
            if (overlay == SpellWheelOverlay.instance) showing = false;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (overlay == SpellBarOverlay.instance) {
            if (!SpellWheelOverlay.instance.active) showing = false;
            renderCards(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight());
            event.setCanceled(true);
        } else if (overlay == SpellWheelOverlay.instance) {
            if (!visible() || minecraft.mouseHandler.isMouseGrabbed()) {
                showing = false;
                return;
            }
            if (!showing) {
                try {
                    var equipped = Utils.getPlayerSpellbookStack(minecraft.player);
                    if (equipped.is(com.mofengbaizhi.tinkersnewlife.content.codex.CodexItems.BOOK.get())) {
                        BOOK.openWithBinding(new CodexAppearance(equipped), equipped);
                    } else {
                        BOOK.open(equipped);
                    }
                } catch (RuntimeException | LinkageError modelFailure) {
                    BOOK.open();
                    TinkersNewlife.LOGGER.debug("Using default spellbook binding", modelFailure);
                }
            }
            showing = !minecraft.options.getCameraType().isFirstPerson()
                    || renderBook(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight());
            if (showing) event.setCanceled(true);
        }
    }

    public static boolean ownsWheel() {
        return showing && visible();
    }

    public static boolean visible() {
        Minecraft minecraft = Minecraft.getInstance();
        return SpellWheelOverlay.instance.active && minecraft.screen == null && !minecraft.options.hideGui
                && minecraft.player != null && ClientMagicData.getSpellSelectionManager().getSpellCount() > 0;
    }

    public static boolean turn(double delta) {
        if (!ownsWheel() || delta == 0) {
            return false;
        }
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        if (count > 1) {
            int direction = delta < 0 ? 1 : -1;
            manager.makeSelection(Math.floorMod(manager.getSelectionIndex() + direction, count));
            CARDS.scroll(direction);
            BOOK.turn(direction);
        }
        return true;
    }

    public static void renderCards(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator()
                || minecraft.screen != null) return;
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        int selected = count == 0 ? 0 : Mth.clamp(manager.getSelectionIndex(), 0, count - 1);
        CARDS.draw(graphics, CurseHudConfig.getSpellX(width), CurseHudConfig.getSpellY(height), selected, count,
                index -> manager.getSpellData(index).getSpell().getSpellIconResource(),
                index -> ClientMagicData.getCooldownPercent(manager.getSpellData(index).getSpell()));
    }

    public static boolean renderBook(GuiGraphics graphics, int width, int height) {
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        int count = manager.getSpellCount();
        if (count == 0) return false;
        int selected = Mth.clamp(manager.getSelectionIndex(), 0, count - 1);
        SpellData data = manager.getSpellData(selected);
        if (data.getSpell().obfuscateStats(Minecraft.getInstance().player)) {
            drawObfuscatedBook(graphics, width, height, data.getSpell().getSpellIconResource(), selected, count);
            return true;
        }
        CastSource source = manager.getSpellSlot(selected).getCastSource();
        BOOK.render(graphics, width, height, page -> drawStats(page, data, source),
                page -> drawLore(page, data, selected, count));
        return true;
    }

    private static void drawObfuscatedBook(GuiGraphics graphics, int width, int height, ResourceLocation icon,
                                           int selected, int count) {
        String title = ChatFormatting.OBFUSCATED + "XXXXXXXXXX";
        String stat = ChatFormatting.OBFUSCATED + "XXXXXX XXX";
        String line = ChatFormatting.OBFUSCATED + "XXXX XXXX XXXX";
        BOOK.render(graphics, width, height,
                page -> BookLayout.stats(page, icon, title, stat, stat, stat, stat, stat),
                page -> BookLayout.lore(page, title, line + "\n" + line + "\n" + stat,
                        title, line + "\n" + stat, selected, count));
    }

    private static void drawStats(GuiGraphics graphics, SpellData data, CastSource source) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        AbstractSpell spell = data.getSpell();
        int level = spell.getLevelFor(data.getLevel(), player);
        BookLayout.stats(graphics, spell.getSpellIconResource(), spell.getDisplayName(player).getString(),
                spell.getSchoolType().getDisplayName().getString(), I18n.get("ui.irons_spellbooks.level", level),
                I18n.get("ui.irons_spellbooks.mana_cost", spell.getManaCost(level)),
                I18n.get("gui.tinkersnewlife.spellbook.cast", Utils.timeFromTicks(spell.getEffectiveCastTime(level, player), 1)),
                I18n.get("ui.irons_spellbooks.cooldown", Utils.timeFromTicks(MagicManager.getEffectiveSpellCooldown(spell, player, source), 1)));
    }

    private static void drawLore(GuiGraphics graphics, SpellData data, int selected, int count) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        AbstractSpell spell = data.getSpell();
        int level = spell.getLevelFor(data.getLevel(), player);
        ResourceLocation id = spell.getSpellResource();
        String guide = "spell." + id.getNamespace() + "." + id.getPath() + ".guide";
        String lore = Language.getInstance().getOrDefault(guide, "").replace("%%", "%");
        String effects = spell.getUniqueInfo(level, player).stream()
                .map(Component::getString).filter(line -> !line.isBlank()).collect(Collectors.joining("\n"));
        String effectTitle = I18n.get("gui.tinkersnewlife.spellbook.effects");
        if (lore.isBlank() && !effects.isBlank()) {
            BookLayout.lore(graphics, effectTitle, effects, selected, count);
            return;
        }
        if (lore.isBlank()) lore = I18n.get("gui.tinkersnewlife.spellbook.unknown");
        BookLayout.lore(graphics, I18n.get("gui.tinkersnewlife.spellbook.lore"), lore,
                effectTitle, effects, selected, count);
    }
}
