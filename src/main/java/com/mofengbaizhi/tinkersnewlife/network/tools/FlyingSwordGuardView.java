package com.mofengbaizhi.tinkersnewlife.network.tools;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record FlyingSwordGuardView(int playerId, Source source, Vec3 position, Vec3 direction) {
    public enum Source {
        MAIN_HAND, OFF_HAND, CURIO;

        public static Source forHand(InteractionHand hand) {
            return hand == InteractionHand.MAIN_HAND ? MAIN_HAND : OFF_HAND;
        }
    }

    public FlyingSwordGuardView(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readEnum(Source.class), readVector(buffer), readVector(buffer));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(playerId);
        buffer.writeEnum(source);
        writeVector(buffer, position);
        writeVector(buffer, direction);
    }

    private static Vec3 readVector(FriendlyByteBuf buffer) {
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }

    private static void writeVector(FriendlyByteBuf buffer, Vec3 value) {
        buffer.writeDouble(value.x).writeDouble(value.y).writeDouble(value.z);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
        context.setPacketHandled(true);
    }

    private static final class Client {
        static void show(FlyingSwordGuardView view) {
            com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordFootRenderHandler.showGuard(
                    view.playerId, view.source, view.position, view.direction);
        }
    }
}
