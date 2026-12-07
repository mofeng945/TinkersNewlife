package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ArtificeWardRenderer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public record PacketArtificeWard(int entity, long started, int slots, int mask, float progress) {
    public PacketArtificeWard(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readLong(), buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readFloat());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeLong(started);
        buf.writeByte(slots);
        buf.writeByte(mask);
        buf.writeFloat(progress);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ArtificeWardRenderer.receive(this)));
        context.setPacketHandled(true);
    }

    public static void send(ServerPlayer player, long started, int slots, int mask, float progress) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new PacketArtificeWard(player.getId(), started, slots, mask, progress));
    }
}
