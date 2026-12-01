package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.unlock.ChestManualRewards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;


/** Award the manual only during unpacking a real structure chest, never from arbitrary loot-table rolls. */
@Mixin(RandomizableContainerBlockEntity.class)
public abstract class AncientManualChestMixin {
    @Redirect(method = "unpackLootTable", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/loot/LootTable;fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V"), require = 1)
    private void tnl$fillAndGrantPage(LootTable table, Container container, LootParams params, long seed) {
        table.fill(container, params, seed);
        if (!(container instanceof ChestBlockEntity chest) || params.getLevel().getBlockEntity(chest.getBlockPos()) != chest
                || !(params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) return;
        ChestManualRewards.grant(params.getLevel(), chest.getBlockPos(), player, table.getLootTableId(), container);
    }
}
