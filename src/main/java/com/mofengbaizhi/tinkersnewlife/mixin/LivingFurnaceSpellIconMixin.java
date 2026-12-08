package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LivingFurnaceSpell;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MeltingHellSpell;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.SlimeTrapSpell;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.MagmaClusterSpell;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.SlimeCannonSpell;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.spells.AbstractSpell", remap = false)
abstract class LivingFurnaceSpellIconMixin {
    @Inject(method = "getSpellIconResource", at = @At("HEAD"), cancellable = true)
    private void tnl$livingFurnaceIcon(CallbackInfoReturnable<ResourceLocation> result) {
        if ((Object) this instanceof LivingFurnaceSpell) {
            result.setReturnValue(new ResourceLocation("tinkersnewlife", "textures/gui/spell_icons/living_furnace_tinkering_filled.png"));
        } else if ((Object) this instanceof MeltingHellSpell) {
            result.setReturnValue(new ResourceLocation("tinkersnewlife", "textures/gui/spell_icons/melting_hell_silhouettes.png"));
        } else if ((Object) this instanceof MagmaClusterSpell) {
            result.setReturnValue(new ResourceLocation("tinkersnewlife", "textures/gui/spell_icons/magma_cluster_burst_filled.png"));
        } else if ((Object) this instanceof SlimeCannonSpell) {
            result.setReturnValue(new ResourceLocation("tinkersnewlife", "textures/gui/spell_icons/slime_cannon_artillery.png"));
        } else if ((Object) this instanceof SlimeTrapSpell) {
            result.setReturnValue(new ResourceLocation("tinkersnewlife", "textures/gui/spell_icons/slime_trap_creeper_offset.png"));
        }
    }
}
