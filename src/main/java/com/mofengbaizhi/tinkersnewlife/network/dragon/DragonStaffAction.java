package com.mofengbaizhi.tinkersnewlife.network.dragon;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;

public record DragonStaffAction(int playerId, int action, Vec3 at, float radius, int ticks, int target) {
    public static final int STOMP = 0;
    public static final int RECALL = 1;
    public static final int RELEASE = 2;
    public static final int BITE = 3;
    public static final int PRISMATIC_RECALL = 4;
    public static final int PRISMATIC_RELEASE = 5;

    public static boolean isRecall(int action) {
        return action == RECALL || action == PRISMATIC_RECALL;
    }

    public static boolean isRelease(int action) {
        return action == RELEASE || action == PRISMATIC_RELEASE;
    }

    public DragonStaffAction(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                buf.readFloat(), buf.readVarInt(), buf.readVarInt());
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(playerId); buf.writeVarInt(action);
        buf.writeDouble(at.x); buf.writeDouble(at.y); buf.writeDouble(at.z);
        buf.writeFloat(radius); buf.writeVarInt(ticks); buf.writeVarInt(target);
    }
    public static void send(ServerPlayer player, int action, Vec3 at, float radius, int ticks, int target) {
        var packet = new DragonStaffAction(player.getId(), action, at, radius, ticks, target);
        for (var viewer : player.serverLevel().players()) {
            if (viewer == player || viewer.distanceToSqr(at) <= 96 * 96 || viewer.distanceToSqr(player) <= 64 * 64)
                TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet);
        }
    }
    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.play(this)));
        context.setPacketHandled(true);
    }
    private static final class Client {
        static void play(DragonStaffAction packet) {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level == null) return;
            int animation = packet.action == STOMP ? 0 : isRecall(packet.action) || isRelease(packet.action) ? 1 : -1;
            if (animation >= 0 && level.getEntity(packet.playerId) instanceof net.minecraft.world.entity.LivingEntity living) {
                com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffAnimation.start(living, animation);
            }
            com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffActionEffects.play(
                    packet.action, packet.at, packet.radius, packet.ticks, packet.target, packet.playerId);
        }
    }
}
