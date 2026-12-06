package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SlimeTrapStruggle(int trapId) {
    public SlimeTrapStruggle(FriendlyByteBuf buffer) { this(buffer.readVarInt()); }
    public void encode(FriendlyByteBuf buffer) { buffer.writeVarInt(trapId); }
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            var player = context.getSender();
            if (player != null && player.getVehicle() instanceof SlimeTrap trap && trap.getId() == trapId) {
                trap.struggle(player);
            }
        });
        context.setPacketHandled(true);
    }
}
