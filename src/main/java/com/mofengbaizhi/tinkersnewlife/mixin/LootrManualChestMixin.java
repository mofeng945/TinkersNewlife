package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.unlock.LootrManualTableAccess;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "noobanidus.mods.lootr.block.entities.LootrChestBlockEntity", remap = false)
abstract class LootrManualChestMixin implements LootrManualTableAccess {
    @Shadow public abstract ResourceLocation getTable();

    @Override
    public ResourceLocation tnl$manualLootTable() {
        return getTable();
    }
}
