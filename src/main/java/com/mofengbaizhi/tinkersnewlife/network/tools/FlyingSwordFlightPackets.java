package com.mofengbaizhi.tinkersnewlife.network.tools;

import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public final class FlyingSwordFlightPackets {
    private FlyingSwordFlightPackets() {}

    public record Request(boolean start) {
        public Request(FriendlyByteBuf buffer) { this(buffer.readBoolean()); }
        public void encode(FriendlyByteBuf buffer) { buffer.writeBoolean(start); }
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> {
                var player = context.getSender();
                if (player != null) FlyingSwordFlight.request(player, start);
            });
            context.setPacketHandled(true);
        }
    }

    public record View(UUID playerId, FlyingSwordFlight.Stage stage, long startedAt) {
        public View(FriendlyByteBuf buffer) {
            this(buffer.readUUID(), buffer.readEnum(FlyingSwordFlight.Stage.class), buffer.readLong());
        }
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(playerId);
            buffer.writeEnum(stage);
            buffer.writeLong(startedAt);
        }
        public void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
            context.setPacketHandled(true);
        }
    }

    private static final class Client {
        static void show(View packet) {
            com.mofengbaizhi.tinkersnewlife.client.renderer.FlyingSwordFlightAnimation.update(
                    packet.playerId, packet.stage, packet.startedAt);
        }
    }
}
