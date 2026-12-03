package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.UpdateModifiersPacket;

import java.util.Map;

@Mixin(value = UpdateModifiersPacket.class, remap = false)
abstract class ModifierSyncDiagnosticsMixin {
    @Inject(method = "getModifier", at = @At("HEAD"), require = 0)
    private static void tnl$logMissingModifier(Map<ModifierId, Modifier> incoming, ModifierId id,
                                               CallbackInfoReturnable<Modifier> cir) {
        var manager = ModifierManager.INSTANCE;
        if (TinkersNewlife.MOD_ID.equals(id.getNamespace()) && !incoming.containsKey(id)
                && manager.getStatic(id) == manager.getDefaultValue()) {
            TinkersNewlife.logSwordModifierRegistry("sync missing " + id);
        }
    }
}
