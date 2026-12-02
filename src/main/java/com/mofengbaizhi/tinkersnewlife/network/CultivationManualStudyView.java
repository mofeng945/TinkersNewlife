package com.mofengbaizhi.tinkersnewlife.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Starts or cancels a cultivation demonstration for the reader and nearby players. */
public record CultivationManualStudyView(int playerId, int duration, InteractionHand hand) {
    public CultivationManualStudyView(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readVarInt(), buffer.readEnum(InteractionHand.class));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(playerId);
        buffer.writeVarInt(duration);
        buffer.writeEnum(hand);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
        context.setPacketHandled(true);
    }

    private static final class Client {
        static void show(CultivationManualStudyView packet) {
            com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking.startCultivation(
                    packet.playerId, packet.duration, packet.hand);
        }
    }
}
