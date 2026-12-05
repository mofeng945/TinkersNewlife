package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LivingFurnaceSpell;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.item.InkItem;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu", remap = false)
abstract class LivingFurnaceScrollForgeMixin extends AbstractContainerMenu {
    protected LivingFurnaceScrollForgeMixin(MenuType<?> type, int id) { super(type, id); }

    @Shadow public abstract Slot getInkSlot();
    @Shadow public abstract Slot getBlankScrollSlot();
    @Shadow public abstract Slot getFocusSlot();
    @Shadow public abstract Slot getResultSlot();

    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
    private void tnl$writeFurnaceScroll(AbstractSpell spell, CallbackInfo ci) {
        if (!(spell instanceof LivingFurnaceSpell furnace)) return;
        ItemStack output = ItemStack.EMPTY;
        if (furnace.allowCrafting() && isItem(getBlankScrollSlot().getItem(), "silky_cloth")
                && isItem(getFocusSlot().getItem(), "seared_brick")
                && getInkSlot().getItem().getItem() instanceof InkItem ink
                && ink.getRarity() != SpellRarity.COMMON) {
            output = new ItemStack(ItemRegistry.SCROLL.get());
            ISpellContainer.createScrollContainer(furnace, furnace.getMinLevelForRarity(ink.getRarity()), output);
        }
        if (!ItemStack.matches(output, getResultSlot().getItem())) {
            getResultSlot().set(output);
            broadcastChanges();
        }
        ci.cancel();
    }

    private static boolean isItem(ItemStack stack, String path) {
        return new ResourceLocation("tconstruct", path).equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }
}
