package com.mofengbaizhi.tinkersnewlife.network.dragon;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.handler.DragonStaffHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.DragonWarOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;

public final class DragonWar {
    private DragonWar() {}
    private static final int HALF_WIDTH = 64;
    private static final long SESSION_TICKS = 6000;
    private static final WeakHashMap<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private record Session(UUID token, ItemStack staff, Level level, BlockPos center, long expires) {}

    public record Begin(UUID rosterToken) {
        public Begin(FriendlyByteBuf buf) { this(buf.readUUID()); }
        public void encode(FriendlyByteBuf buf) { buf.writeUUID(rosterToken); }
        public void handle(Supplier<NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                var player = context.getSender();
                if (player == null || !DragonCards.valid(player, rosterToken) || player.isPassenger()) return;
                ListTag roster = DragonStaffHandler.warRoster(player);
                if (roster == null) return;
                var session = new Session(UUID.randomUUID(), player.getMainHandItem(), player.level(), player.blockPosition(),
                        player.level().getGameTime() + SESSION_TICKS);
                SESSIONS.put(player, session);
                send(player, new View(session.token, session.center, deployable(roster), allies(player, session, roster), true));
            });
            context.setPacketHandled(true);
        }
    }

    public record Command(UUID token, int action, UUID dragon, BlockPos position, int targetEntity, net.minecraft.resources.ResourceLocation spell) {
        public Command(UUID token, int action, UUID dragon, BlockPos position, int targetEntity) {
            this(token, action, dragon, position, targetEntity, null);
        }
        public Command(FriendlyByteBuf buf) { this(buf.readUUID(), buf.readVarInt(), buf.readUUID(), buf.readBlockPos(), buf.readVarInt(), buf.isReadable() ? buf.readResourceLocation() : null); }
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(token); buf.writeVarInt(action); buf.writeUUID(dragon); buf.writeBlockPos(position); buf.writeVarInt(targetEntity);
            if (spell != null) buf.writeResourceLocation(spell);
        }
        public void handle(Supplier<NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                var player = context.getSender();
                if (player != null) execute(player, this);
            });
            context.setPacketHandled(true);
        }
    }

    public static void refresh(ServerPlayer player) {
        var session = SESSIONS.get(player);
        if (session == null || player.level() != session.level || player.getMainHandItem() != session.staff) return;
        var roster = DragonStaffHandler.warRoster(player);
        if (roster != null) send(player, new View(session.token, session.center, deployable(roster), allies(player, session, roster), false));
    }

    private static void execute(ServerPlayer player, Command cmd) {
        var session = SESSIONS.get(player);
        if (session == null || !session.token.equals(cmd.token) || !player.isAlive() || player.isSpectator()
                || player.isPassenger() || player.level() != session.level || player.getMainHandItem() != session.staff
                || player.level().getGameTime() > session.expires || !inside(session, player.blockPosition())) return;
        if (cmd.action < 0 || cmd.action > 10) return;
        ListTag roster = DragonStaffHandler.warRoster(player);
        if (roster == null) return;
        var level = player.serverLevel();
        if (cmd.action == 8) {
            send(player, new View(session.token, session.center, deployable(roster), allies(player, session, roster), false));
            return;
        }
        if (cmd.action == 7) {
            SESSIONS.remove(player);
            DragonCards.open(player, roster, true);
            return;
        }
        if (cmd.action == 0) {
            if (!slot(roster, cmd.dragon, 1)
                    || !inside(session, cmd.position) || !level.isLoaded(cmd.position)) return;
            DragonStaffHandler.releaseSelected(player, cmd.dragon, cmd.position);
            var latest = DragonStaffHandler.warRoster(player);
            if (latest != null) send(player, new View(session.token, session.center, deployable(latest), allies(player, session, latest), false));
            return;
        }
        Entity entity = level.getEntity(cmd.dragon);
        if (!slot(roster, cmd.dragon, 0) || !(entity instanceof TamableAnimal dragon) || !dragon.isAlive()
                || !dragon.isOwnedBy(player) || !inside(session, dragon.blockPosition())) return;
        if (cmd.action == 6) {
            DragonStaffHandler.recallWarDragon(player, dragon);
            var latest = DragonStaffHandler.warRoster(player);
            if (latest != null) send(player, new View(session.token, session.center, deployable(latest), allies(player, session, latest), false));
            return;
        }
        if (cmd.action == 9) {
            var choices = com.mofengbaizhi.tinkersnewlife.content.handler.DragonSpellMagic.choices(player, dragon).stream()
                    .limit(64).map(c -> new SpellOption(c.id(), c.name(), c.level())).toList();
            TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SpellMenu(session.token, cmd.dragon, choices));
            return;
        }
        LivingEntity target = null;
        if (cmd.action == 10 || cmd.action == 2 || cmd.action == 3 && cmd.targetEntity >= 0) {
            if (!(level.getEntity(cmd.targetEntity) instanceof LivingEntity living) || living == dragon || living == player
                    || !living.isAlive() || living.isSpectator() || dragon.isAlliedTo(living) || living.isAlliedTo(dragon)
                    || !inside(session, living.blockPosition()) || (living instanceof net.minecraft.world.entity.OwnableEntity own
                    && player.getUUID().equals(own.getOwnerUUID()))) return;
            target = living;
        }
        BlockPos aim = target != null ? target.blockPosition() : cmd.position;
        if (cmd.action <= 3 && (!inside(session, aim) || !level.isLoaded(aim))) return;
        if (cmd.action == 10) {
            if (cmd.spell != null && target != null && level.isLoaded(aim)
                    && !com.mofengbaizhi.tinkersnewlife.content.handler.DragonSpellMagic.cast(player, dragon, target, cmd.spell)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("screen.tinkersnewlife.dragon_war.spell_failed"), true);
            }
            return;
        }
        if (DragonWarOrders.apply(player, dragon, cmd.action, aim, target)) DragonStaffHandler.staffStomp(player);
    }

    private static boolean inside(Session session, BlockPos pos) {
        return inHorizontalArea(session.center, pos)
                && pos.getY() >= session.level.getMinBuildHeight() && pos.getY() < session.level.getMaxBuildHeight();
    }
    public static boolean inHorizontalArea(BlockPos center, BlockPos pos) {
        long x = (long)pos.getX() - center.getX(), z = (long)pos.getZ() - center.getZ();
        return x >= -HALF_WIDTH && x < HALF_WIDTH && z >= -HALF_WIDTH && z < HALF_WIDTH;
    }
    private static boolean slot(ListTag roster, UUID id, int state) {
        for (int i = 0; i < roster.size(); i++) {
            var entry = roster.getCompound(i);
            if (entry.getInt("state") == state && id.toString().equals(entry.getString("uuid"))) return true;
        }
        return false;
    }
    private static Set<UUID> allies(ServerPlayer player, Session session, ListTag roster) {
        Set<UUID> ids = new HashSet<>();
        for (int i = 0; i < roster.size() && ids.size() < 128; i++) {
            var entry = roster.getCompound(i);
            if (entry.getInt("state") != 0) continue;
            try {
                UUID id = UUID.fromString(entry.getString("uuid"));
                if (player.serverLevel().getEntity(id) instanceof TamableAnimal dragon && dragon.isAlive()
                        && dragon.isOwnedBy(player) && inside(session, dragon.blockPosition())) ids.add(id);
            } catch (IllegalArgumentException ignored) { }
        }
        return ids;
    }
    private static void send(ServerPlayer player, View view) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), view);
    }
    public record DeployOption(UUID id, String name) {
        DeployOption(FriendlyByteBuf buf) { this(buf.readUUID(), buf.readUtf(256)); }
        void encode(FriendlyByteBuf buf) { buf.writeUUID(id); buf.writeUtf(name, 256); }
    }

    private static java.util.List<DeployOption> deployable(ListTag roster) {
        var options = new java.util.ArrayList<DeployOption>();
        for (int i = 0; i < roster.size() && options.size() < 128; i++) {
            var entry = roster.getCompound(i);
            if (entry.getInt("state") != 1 || entry.contains("TnlDragonReviveAt")
                    || entry.getCompound("data").getFloat("Health") <= 0) continue;
            try {
                var name = entry.getString("name");
                options.add(new DeployOption(UUID.fromString(entry.getString("uuid")), name.substring(0, Math.min(256, name.length()))));
            } catch (IllegalArgumentException ignored) { }
        }
        return options;
    }

    public record View(UUID token, BlockPos center, java.util.List<DeployOption> deployment, Set<UUID> allies, boolean open) {
        public View(FriendlyByteBuf buf) { this(buf.readUUID(), buf.readBlockPos(), buf.readList(DeployOption::new),
                Set.copyOf(buf.readList(FriendlyByteBuf::readUUID)), buf.readBoolean()); }
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(token); buf.writeBlockPos(center); buf.writeCollection(deployment, (b, option) -> option.encode(b));
            buf.writeCollection(allies, FriendlyByteBuf::writeUUID); buf.writeBoolean(open);
        }
        public void handle(Supplier<NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.show(this)));
            context.setPacketHandled(true);
        }
    }
    public record SpellOption(net.minecraft.resources.ResourceLocation id, String name, int level) {
        SpellOption(FriendlyByteBuf buf) { this(buf.readResourceLocation(), buf.readUtf(256), buf.readVarInt()); }
        void encode(FriendlyByteBuf buf) { buf.writeResourceLocation(id); buf.writeUtf(name, 256); buf.writeVarInt(level); }
    }
    public record SpellMenu(UUID token, UUID dragon, java.util.List<SpellOption> choices) {
        public SpellMenu(FriendlyByteBuf buf) { this(buf.readUUID(), buf.readUUID(), buf.readList(SpellOption::new)); }
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(token); buf.writeUUID(dragon); buf.writeCollection(choices, (b, c) -> c.encode(b));
        }
        public void handle(Supplier<NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.showSpells(this)));
            context.setPacketHandled(true);
        }
    }

    private static final class Client {
        static void showSpells(SpellMenu menu) {
            com.mofengbaizhi.tinkersnewlife.client.screen.DragonWarScreen.showSpells(menu.token, menu.dragon, menu.choices);
        }
        static void show(View view) {
            if (view.open && net.minecraft.client.Minecraft.getInstance().screen instanceof
                    com.mofengbaizhi.tinkersnewlife.client.screen.DragonCardsScreen parent) {
                com.mofengbaizhi.tinkersnewlife.client.screen.DragonWarScreen.open(parent, view.token, view.center, view.deployment, view.allies);
            } else if (!view.open) {
                com.mofengbaizhi.tinkersnewlife.client.screen.DragonWarScreen.updateRoster(view.token, view.deployment, view.allies);
            }
        }
    }
}
