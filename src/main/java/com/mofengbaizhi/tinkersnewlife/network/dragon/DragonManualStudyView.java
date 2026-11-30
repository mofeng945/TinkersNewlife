package com.mofengbaizhi.tinkersnewlife.network.dragon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record DragonManualStudyView(int playerId, int duration) {
    public DragonManualStudyView(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readVarInt()); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(playerId); buf.writeVarInt(duration); }
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
        ctx.setPacketHandled(true);
    }
    private static final class Client {
        static void show(DragonManualStudyView packet) {
            com.mofengbaizhi.tinkersnewlife.client.renderer.DragonManualThinking.start(packet.playerId, packet.duration);
        }
    }
}
