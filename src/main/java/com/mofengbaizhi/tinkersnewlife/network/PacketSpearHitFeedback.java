package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.client.handler.SpearFirstPersonHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PacketSpearHitFeedback() {
    public PacketSpearHitFeedback(FriendlyByteBuf ignored) { this(); }
    public void encode(FriendlyByteBuf ignored) {}

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> SpearFirstPersonHandler.recordChargeHit()));
        context.setPacketHandled(true);
    }
}
