package com.mofengbaizhi.starall_lib.api;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.SimpleChannel;

/** Register in identical order on both sides. Use one registrar per channel during mod construction. */
public final class PacketRegistrar {
    private final SimpleChannel channel;
    private int packetId;

    public PacketRegistrar(SimpleChannel channel) {
        this.channel = channel;
    }

    /** Preserve the wire ID of a retired packet. */
    public void reserve() {
        packetId++;
    }

    public <T> void toServer(Class<T> clazz,
                             BiConsumer<T, FriendlyByteBuf> encoder,
                             Function<FriendlyByteBuf, T> decoder,
                             BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        channel.registerMessage(packetId++, clazz, encoder, decoder, handler,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public <T> void toClient(Class<T> clazz,
                             BiConsumer<T, FriendlyByteBuf> encoder,
                             Function<FriendlyByteBuf, T> decoder,
                             BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        channel.registerMessage(packetId++, clazz, encoder, decoder, handler,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
