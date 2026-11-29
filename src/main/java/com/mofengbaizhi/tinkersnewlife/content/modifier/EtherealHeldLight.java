package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModBlocks;
import com.mofengbaizhi.tinkersnewlife.content.block.EtherealLightBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Maintains a real block-light source for an active tool in either hand. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class EtherealHeldLight {
    private EtherealHeldLight() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || (player.tickCount & 3) != 0 || !holdsActiveTool(player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Block light = ModBlocks.ETHEREAL_LIGHT.get();
        BlockPos pos = findPosition(level, player, light);
        if (pos == null) return;

        BlockState previous = level.getBlockState(pos);
        if (previous.is(Blocks.AIR) || previous.is(Blocks.CAVE_AIR)) {
            level.setBlock(pos, light.defaultBlockState().setValue(EtherealLightBlock.CAVE_AIR,
                    previous.is(Blocks.CAVE_AIR)), EtherealLightBlock.UPDATE_FLAGS);
        }
    }

    /** No player/level references or timestamps survive in memory; the block tick checks live players. */
    public static boolean isInUse(ServerLevel level, BlockPos pos) {
        Block light = ModBlocks.ETHEREAL_LIGHT.get();
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(2),
                EtherealHeldLight::holdsActiveTool)) {
            if (pos.equals(findPosition(level, player, light))) return true;
        }
        return false;
    }

    private static boolean holdsActiveTool(ServerPlayer player) {
        return !player.isRemoved() && player.isAlive() && !player.isSpectator()
                && (EtherealModifier.active(player.getMainHandItem())
                || EtherealModifier.active(player.getOffhandItem()));
    }

    private static BlockPos findPosition(ServerLevel level, ServerPlayer player, Block light) {
        BlockPos eyes = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        if (canUse(level, eyes, light)) return eyes;
        BlockPos feet = player.blockPosition();
        return !feet.equals(eyes) && canUse(level, feet, light) ? feet : null;
    }

    private static boolean canUse(ServerLevel level, BlockPos pos, Block light) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        BlockState state = chunk.getBlockState(pos);
        return state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(light);
    }
}
