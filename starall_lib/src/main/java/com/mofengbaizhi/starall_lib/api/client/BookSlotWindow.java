package com.mofengbaizhi.starall_lib.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public final class BookSlotWindow {
    public static final int VISIBLE = 15;
    private static final int COLUMNS = 5;
    private int capacity;
    private int offset;

    public void resize(int count) {
        capacity = Mth.clamp(count, 0, Byte.MAX_VALUE + 1);
        offset = Math.min(offset, lastOffset());
    }

    public int offset() {
        return offset;
    }

    public int visibleCount() {
        return Math.min(VISIBLE, capacity - offset);
    }

    private int lastOffset() {
        return Math.max(0, (capacity - VISIBLE + COLUMNS - 1) / COLUMNS) * COLUMNS;
    }

    public boolean scroll(double delta) {
        if (delta == 0) return false;
        int next = Mth.clamp(offset + (delta < 0 ? COLUMNS : -COLUMNS), 0, lastOffset());
        if (next == offset) return false;
        offset = next;
        return true;
    }

    public void drawScrollbar(GuiGraphics graphics, int left, int top) {
        if (capacity <= VISIBLE) return;
        int thumb = Math.max(6, 55 * VISIBLE / capacity);
        int start = top + (55 - thumb) * offset / lastOffset();
        graphics.fill(left, top, left + 2, top + 55, 0xff594333);
        graphics.fill(left, start, left + 2, start + thumb, 0xffffcc66);
    }
}
