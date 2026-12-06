package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public record ClayTauntFeedback(int targetId) {
    public static void showOn(Mob target) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> target),
                new ClayTauntFeedback(target.getId()));
    }

    public ClayTauntFeedback(FriendlyByteBuf buffer) {
        this(buffer.readVarInt());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(targetId);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
        context.setPacketHandled(true);
    }

    private static final class Client {
        private static void show(ClayTauntFeedback packet) {
            com.mofengbaizhi.tinkersnewlife.client.handler.ClayTauntIndicator.show(packet.targetId());
        }
    }
}
