package com.mofengbaizhi.tinkersnewlife.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mofengbaizhi.tinkersnewlife.content.unlock.ChestManualRewards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Award the manual after a real structure chest unpacks its loot. */
@Mixin(RandomizableContainerBlockEntity.class)
public abstract class AncientManualChestMixin {
    @Unique
    private ResourceLocation tnl$readLootTable() {
        return ObfuscationReflectionHelper.getPrivateValue(
                RandomizableContainerBlockEntity.class, (RandomizableContainerBlockEntity) (Object) this, "f_59605_");
    }

    @Inject(method = "unpackLootTable", at = @At("HEAD"))
    private void tnl$rememberLootTable(Player player, CallbackInfo ci, @Share("manualLoot") LocalRef<ResourceLocation> loot) {
        if (player instanceof ServerPlayer && (Object) this instanceof ChestBlockEntity) loot.set(tnl$readLootTable());
    }

    @Inject(method = "unpackLootTable", at = @At("RETURN"))
    private void tnl$grantPage(Player player, CallbackInfo ci, @Share("manualLoot") LocalRef<ResourceLocation> loot) {
        ResourceLocation unpacked = loot.get();
        if (unpacked == null || tnl$readLootTable() != null || !(player instanceof ServerPlayer serverPlayer)
                || !((Object) this instanceof ChestBlockEntity chest) || !(chest.getLevel() instanceof ServerLevel level)
                || level.getBlockEntity(chest.getBlockPos()) != chest) return;
        ChestManualRewards.grant(level, chest.getBlockPos(), serverPlayer, unpacked, chest);
    }
}
