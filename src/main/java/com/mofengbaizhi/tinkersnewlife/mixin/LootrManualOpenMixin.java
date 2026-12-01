package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.unlock.ChestManualRewards;
import com.mofengbaizhi.tinkersnewlife.content.unlock.LootrManualTableAccess;
import org.spongepowered.asm.mixin.Unique;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "noobanidus.mods.lootr.util.ChestUtil", remap = false)
abstract class LootrManualOpenMixin {
    @Redirect(method = "handleLootChest", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/entity/player/Player;m_5893_(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"), require = 0)
    private static OptionalInt tnl$openPersonalChest(Player player, MenuProvider menu, Block block, Level level, BlockPos pos, Player opener) {
        return tnl$openAndGrant(player, menu, level, pos);
    }

    @Redirect(method = "handleLootChest", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"), require = 0)
    private static OptionalInt tnl$openPersonalChestMapped(Player player, MenuProvider menu, Block block, Level level, BlockPos pos, Player opener) {
        return tnl$openAndGrant(player, menu, level, pos);
    }

    @Unique
    private static OptionalInt tnl$openAndGrant(Player player, MenuProvider menu, Level level, BlockPos pos) {
        OptionalInt result = player.openMenu(menu);
        if (result.isPresent() && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel
                && menu instanceof Container inventory && level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                && chest instanceof LootrManualTableAccess access) {
            ChestManualRewards.grant(serverLevel, pos, serverPlayer, access.tnl$manualLootTable(), inventory);
        }
        return result;
    }
}
