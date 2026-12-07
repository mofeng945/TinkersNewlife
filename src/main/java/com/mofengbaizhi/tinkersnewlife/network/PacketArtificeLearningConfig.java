package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.config.ModConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public record PacketArtificeLearningConfig(boolean required) {
    private static boolean clientRequiresLearning = true;

    public PacketArtificeLearningConfig(FriendlyByteBuf buffer) {
        this(buffer.readBoolean());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeBoolean(required);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> clientRequiresLearning = required);
        context.setPacketHandled(true);
    }

    public static boolean requiresLearning(@Nullable Player player) {
        return player != null && player.level().isClientSide
                ? clientRequiresLearning : serverRequiresLearning();
    }

    public static void send(ServerPlayer player) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new PacketArtificeLearningConfig(serverRequiresLearning()));
    }

    private static boolean serverRequiresLearning() {
        return !ModConfig.SPEC.isLoaded() || ModConfig.ARTIFICE_REQUIRES_LEARNING.get();
    }
}
