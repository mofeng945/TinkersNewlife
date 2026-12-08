package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SlimeCannonLaunch(int cannonId) {
    public SlimeCannonLaunch(FriendlyByteBuf buf) { this(buf.readVarInt()); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(cannonId); }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            var player = context.getSender();
            if (player != null && player.getVehicle() instanceof SlimeCannon cannon && cannon.getId() == cannonId) {
                cannon.launch(player);
            }
        });
        context.setPacketHandled(true);
    }
}
