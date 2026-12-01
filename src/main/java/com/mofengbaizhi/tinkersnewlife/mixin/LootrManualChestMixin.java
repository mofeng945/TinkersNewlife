package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.unlock.ChestManualRewards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "noobanidus.mods.lootr.block.entities.LootrChestBlockEntity", remap = false)
abstract class LootrManualChestMixin {
    @Shadow public abstract ResourceLocation getTable();

    @Inject(method = "unpackLootTable(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/Container;Lnet/minecraft/resources/ResourceLocation;J)V",
            at = {
                    @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;m_287188_(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V", shift = At.Shift.AFTER),
                    @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V", shift = At.Shift.AFTER)
            }, require = 1)
    private void tnl$grantPersonalManual(Player opener, Container inventory, ResourceLocation table, long seed, CallbackInfo ci) {
        ChestBlockEntity chest = (ChestBlockEntity) (Object) this;
        if (opener instanceof ServerPlayer player && chest.getLevel() instanceof ServerLevel level
                && level.getBlockEntity(chest.getBlockPos()) == chest) {
            ChestManualRewards.grant(level, chest.getBlockPos(), player, table != null ? table : getTable(), inventory);
        }
    }
}
