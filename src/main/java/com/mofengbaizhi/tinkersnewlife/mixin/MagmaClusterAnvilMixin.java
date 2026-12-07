package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MagmaClusterSpell;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.arcane_anvil.ArcaneAnvilMenu", remap = false)
abstract class MagmaClusterAnvilMixin {
    @Redirect(method = {"createResult", "m_6640_"}, at = @At(value = "INVOKE",
            target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;getMaxLevel()I"))
    private int tnl$limitClusterScroll(AbstractSpell spell) {
        int limit = spell.getMaxLevel();
        return spell instanceof MagmaClusterSpell ? Math.min(MagmaClusterSpell.MAX_SCROLL_LEVEL, limit) : limit;
    }
}
