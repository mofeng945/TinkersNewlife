package com.mofengbaizhi.tinkersnewlife.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import java.util.UUID;

public record PacketMeltingHell(UUID owner, BlockPos center, int size, long start, long end) {
    public PacketMeltingHell(FriendlyByteBuf buffer) {
        this(buffer.readUUID(), buffer.readBlockPos(), buffer.readVarInt(), buffer.readLong(), buffer.readLong());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUUID(owner);
        buffer.writeBlockPos(center);
        buffer.writeVarInt(size);
        buffer.writeLong(start);
        buffer.writeLong(end);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.mofengbaizhi.tinkersnewlife.client.renderer.MeltingHellRenderer.receive(this)));
        context.setPacketHandled(true);
    }
}
