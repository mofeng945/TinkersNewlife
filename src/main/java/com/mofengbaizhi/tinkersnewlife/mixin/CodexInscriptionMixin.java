package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.ScrollableSpells;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen", remap = false)
abstract class CodexInscriptionMixin implements ScrollableSpells {
    @Shadow private int selectedSpellIndex;
    @Shadow private void generateSpellSlots() { throw new AssertionError(); }
    @Shadow private void setSelectedIndex(int index) { throw new AssertionError(); }
    @Shadow private boolean isSpellBookSlotted() { throw new AssertionError(); }
    @Unique private int tnl$offset;
    @Unique private int tnl$capacity;

    @Inject(method = "onSpellBookSlotChanged", at = @At("HEAD"))
    private void tnl$clearEmptyBook(CallbackInfo callback) {
        if (!isSpellBookSlotted()) {
            tnl$offset = 0;
            tnl$capacity = 0;
        }
    }

    @Redirect(method = "generateSpellSlots", at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/api/spells/ISpellContainer;getAllSpells()[Lio/redspace/ironsspellbooks/api/spells/SpellSlot;"))
    private SpellSlot[] tnl$visibleSlots(ISpellContainer container) {
        SpellSlot[] slots = container.getAllSpells();
        tnl$capacity = Math.min(slots.length, Byte.MAX_VALUE + 1);
        tnl$offset = Math.min(tnl$offset, tnl$lastOffset());
        if (selectedSpellIndex >= slots.length - tnl$offset) selectedSpellIndex = -1;
        return tnl$offset == 0 ? slots : Arrays.copyOfRange(slots, tnl$offset, Math.min(slots.length, tnl$offset + 15));
    }

    @Redirect(method = "generateSpellSlots", at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/api/spells/ISpellContainer;getMaxSpellCount()I"))
    private int tnl$visibleCount(ISpellContainer container) {
        return tnl$capacity - tnl$offset;
    }

    @Inject(method = "setSelectedIndex", at = @At("HEAD"), cancellable = true)
    private void tnl$selectAbsoluteSlot(int index, CallbackInfo callback) {
        if (tnl$offset == 0 || index < 0) return;
        callback.cancel();
        Minecraft minecraft = Minecraft.getInstance();
        if (index >= 15 || index + tnl$offset >= tnl$capacity || minecraft.gameMode == null) return;
        selectedSpellIndex = index;
        int menuId = ((AbstractContainerScreen<?>)(Object)this).getMenu().containerId;
        minecraft.gameMode.handleInventoryButtonClick(menuId, index + tnl$offset);
    }

    @Unique
    private int tnl$lastOffset() {
        return Math.max(0, (tnl$capacity - 15 + 4) / 5) * 5;
    }

    @Inject(method = "renderSpells", at = @At("RETURN"))
    private void tnl$scrollPosition(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callback) {
        if (tnl$capacity <= 15) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
        int left = screen.getGuiLeft() + 163;
        int top = screen.getGuiTop() + 15;
        int thumb = Math.max(6, 55 * 15 / tnl$capacity);
        int start = top + (55 - thumb) * tnl$offset / tnl$lastOffset();
        graphics.fill(left, top, left + 2, top + 55, 0xff594333);
        graphics.fill(left, start, left + 2, start + thumb, 0xffffcc66);
    }

    @Override
    public boolean tnl$scrollSpells(double delta) {
        if (tnl$capacity <= 15 || delta == 0 || !isSpellBookSlotted()) return false;
        int next = Mth.clamp(tnl$offset + (delta < 0 ? 5 : -5), 0, tnl$lastOffset());
        if (next != tnl$offset) {
            int previous = selectedSpellIndex < 0 ? next : selectedSpellIndex + tnl$offset;
            tnl$offset = next;
            generateSpellSlots();
            setSelectedIndex(Mth.clamp(previous - next, 0, Math.min(14, tnl$capacity - next - 1)));
        }
        return true;
    }
}
