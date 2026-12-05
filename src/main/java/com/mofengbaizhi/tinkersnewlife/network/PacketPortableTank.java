package com.mofengbaizhi.tinkersnewlife.network;

import com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record PacketPortableTank(int menuId, CompoundTag snapshot) {
    public PacketPortableTank(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readNbt()); }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(menuId);
        buf.writeNbt(snapshot);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> receive(this)));
        context.setPacketHandled(true);
    }

    private static void receive(PacketPortableTank packet) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (packet.snapshot != null && player != null && player.containerMenu instanceof PortableTankMenu menu
                && menu.containerId == packet.menuId) menu.receiveSnapshot(packet.snapshot);
    }
}
