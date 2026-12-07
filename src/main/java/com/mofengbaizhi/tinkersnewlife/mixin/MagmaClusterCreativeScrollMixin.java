package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MagmaClusterSpell;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.registries.CreativeTabRegistry", remap = false)
abstract class MagmaClusterCreativeScrollMixin {
    @Redirect(method = "lambda$fillCreativeTabs$13", require = 1,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getMaxLevel()I"))
    private static int tnl$capCreativeScrolls(AbstractSpell spell) {
        int max = spell.getMaxLevel();
        return spell instanceof MagmaClusterSpell ? Math.min(max, MagmaClusterSpell.MAX_SCROLL_LEVEL) : max;
    }
}
