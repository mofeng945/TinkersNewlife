package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.CodexCapacity;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.TinkersCodexItem;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableMenu", remap = false)
abstract class CodexInscriptionGuardMixin {
    @Shadow public abstract Slot getSpellBookSlot();
    @Shadow public abstract Slot getResultSlot();

    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true, require = 0)
    private void tnl$protectUnavailableSpells(CallbackInfo callback) {
        ItemStack book = getSpellBookSlot().getItem();
        if (book.getItem() instanceof TinkersCodexItem && !CodexCapacity.canEdit(book)) {
            if (getResultSlot().hasItem()) getResultSlot().set(ItemStack.EMPTY);
            callback.cancel();
        }
    }
}
