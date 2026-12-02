package com.mofengbaizhi.tinkersnewlife.client.screen;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.CultivationManuscriptText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.ClientBookRegistry;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

import java.util.ArrayList;
import java.util.List;

/** Optional Patchouli page, loaded only when Patchouli is available on the client. */
public final class CultivationManuscriptPage extends BookPage {
    private String title;
    private String text;
    private transient List<List<FormattedCharSequence>> paragraphs;

    public static void register() {
        ClientBookRegistry.INSTANCE.pageTypes.put(TinkersNewlife.prefix("cultivation_manuscript"),
                CultivationManuscriptPage.class);
    }

    @Override
    public void onDisplayed(GuiBookEntry parent, int left, int top) {
        super.onDisplayed(parent, left, top);
        paragraphs = new ArrayList<>();
        for (String paragraph : text.split("\\$\\(br2\\)")) {
            paragraphs.add(fontRenderer.split(CultivationManuscriptText.weather(paragraph), 116));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        float y = -4;
        if (title != null && !title.isEmpty()) {
            parent.drawCenteredStringNoShadow(graphics, title, 58, 0, book.headerColor);
            GuiBook.drawSeparator(graphics, book, 0, 12);
            y = 22;
        }
        for (var paragraph : paragraphs) {
            for (var line : paragraph) {
                CultivationManuscriptText.draw(fontRenderer, line, 0, y, 0xFF000000 | book.textColor,
                        graphics.pose(), graphics.bufferSource(), 15728880);
                y += 10;
            }
            y += 10;
        }
    }
}
