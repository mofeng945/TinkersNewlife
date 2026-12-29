package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.codex.ScrollableSpells;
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
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mofengbaizhi.starall_lib.api.client.BookSlotWindow;
import java.util.Arrays;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableScreen", remap = false)
abstract class CodexInscriptionMixin implements ScrollableSpells {
    @Shadow private int selectedSpellIndex;
    @Shadow private void generateSpellSlots() { throw new AssertionError(); }
    @Shadow private void setSelectedIndex(int index) { throw new AssertionError(); }
    @Shadow private boolean isSpellBookSlotted() { throw new AssertionError(); }
    @Unique private final BookSlotWindow tnl$slots = new BookSlotWindow();
    @Unique private boolean tnl$countMatched;
    @Unique private int tnl$originalSize;

    @Inject(method = "onSpellBookSlotChanged", at = @At("HEAD"))
    private void tnl$clearEmptyBook(CallbackInfo callback) {
        if (!isSpellBookSlotted()) {
            tnl$slots.resize(0);
        }
    }

    @ModifyExpressionValue(method = "generateSpellSlots", require = 0, at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/api/spells/ISpellContainer;getAllSpells()[Lio/redspace/ironsspellbooks/api/spells/SpellSlot;"))
    private SpellSlot[] tnl$visibleSlots(SpellSlot[] slots) {
        tnl$countMatched = false;
        tnl$originalSize = slots.length;
        tnl$slots.resize(slots.length);
        int offset = tnl$slots.offset();
        if (offset == 0) return slots;
        if (selectedSpellIndex >= tnl$slots.visibleCount()) selectedSpellIndex = -1;
        return Arrays.copyOfRange(slots, offset, offset + tnl$slots.visibleCount());
    }

    @ModifyExpressionValue(method = "generateSpellSlots", require = 0, at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/api/spells/ISpellContainer;getMaxSpellCount()I"))
    private int tnl$visibleCount(int original) {
        tnl$countMatched = original == tnl$originalSize;
        return tnl$slots.offset() == 0 ? original : Math.min(original, tnl$slots.visibleCount());
    }

    @Inject(method = "setSelectedIndex", at = @At("HEAD"), cancellable = true)
    private void tnl$selectAbsoluteSlot(int index, CallbackInfo callback) {
        if (tnl$slots.offset() == 0 || index < 0) return;
        callback.cancel();
        Minecraft minecraft = Minecraft.getInstance();
        if (index >= tnl$slots.visibleCount() || minecraft.gameMode == null) return;
        selectedSpellIndex = index;
        int menuId = ((AbstractContainerScreen<?>)(Object)this).getMenu().containerId;
        minecraft.gameMode.handleInventoryButtonClick(menuId, index + tnl$slots.offset());
    }

    @Inject(method = "renderSpells", at = @At("RETURN"))
    private void tnl$scrollPosition(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callback) {
        if (!tnl$countMatched) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
        tnl$slots.drawScrollbar(graphics, screen.getGuiLeft() + 163, screen.getGuiTop() + 15);
    }

    @Override
    public boolean tnl$scrollSpells(double delta) {
        if ((!tnl$countMatched && tnl$slots.offset() == 0) || !isSpellBookSlotted()) return false;
        int previous = selectedSpellIndex + tnl$slots.offset();
        if (!tnl$slots.scroll(delta)) return false;
        int next = selectedSpellIndex < 0 ? 0 : previous - tnl$slots.offset();
        generateSpellSlots();
        if (tnl$slots.visibleCount() > 0) setSelectedIndex(Mth.clamp(next, 0, tnl$slots.visibleCount() - 1));
        return true;
    }
}
