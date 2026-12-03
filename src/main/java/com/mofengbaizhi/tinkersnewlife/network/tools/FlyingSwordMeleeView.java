package com.mofengbaizhi.tinkersnewlife.network.tools;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public record FlyingSwordMeleeView(int playerId, int targetId) {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && FlyingSwordFormation.isSword(player.getMainHandItem())) {
            TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player),
                    new FlyingSwordMeleeView(player.getId(), event.getTarget().getId()));
        }
    }

    public FlyingSwordMeleeView(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readVarInt());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(playerId);
        buffer.writeVarInt(targetId);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
        context.setPacketHandled(true);
    }

    private static final class Client {
        static void show(FlyingSwordMeleeView packet) {
            com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordMeleeAnimation.observe(packet.playerId, packet.targetId);
        }
    }
}
