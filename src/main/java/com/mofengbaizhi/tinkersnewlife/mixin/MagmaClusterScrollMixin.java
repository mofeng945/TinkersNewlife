package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MagmaClusterSpell;
import com.mojang.serialization.Codec;
import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.backwards_compat.CodecHelper", remap = false)
abstract class MagmaClusterScrollMixin {
    @Inject(method = "set", at = @At("HEAD"), cancellable = true, require = 1)
    private static void tnl$capScrollLevel(ItemStack stack, String key, Codec<?> codec, Object value, CallbackInfo ci) {
        if (!ISpellContainer.NBT.equals(key) || !(stack.getItem() instanceof IScroll)
                || !(value instanceof ISpellContainer container)) return;
        var spell = container.getSpellAtIndex(0);
        if (!(spell.getSpell() instanceof MagmaClusterSpell) || spell.getLevel() <= MagmaClusterSpell.MAX_SCROLL_LEVEL) return;

        var adjusted = container.mutableCopy();
        adjusted.removeSpellAtIndex(0);
        adjusted.addSpellAtIndex(spell.getSpell(), MagmaClusterSpell.MAX_SCROLL_LEVEL, 0, true);
        ISpellContainer.set(stack, adjusted.toImmutable());
        ci.cancel();
    }
}
