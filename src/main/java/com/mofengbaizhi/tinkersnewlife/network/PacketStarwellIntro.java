package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.client.handler.StarwellIntro;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PacketStarwellIntro(BlockPos altar, long start, int bossId) {
    public static final int IMPACT = 90;
    public static final int REVEAL = 110;
    public static final int END = 284;

    public PacketStarwellIntro(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readLong(), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(altar);
        buf.writeLong(start);
        buf.writeVarInt(bossId);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> StarwellIntro.receive(this)));
        context.setPacketHandled(true);
    }
}
