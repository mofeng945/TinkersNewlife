package com.mofengbaizhi.tinkersnewlife.content.unlock;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Commits the existing unlock only after an uninterrupted server-side study. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class DragonManualStudy {
    public static final int DURATION = 90;
    private record Study(ServerLevel world, InteractionHand hand, ItemStack page, long end) {}
    private static final Map<UUID, Study> STUDIES = new HashMap<>();
    private static final String MESSAGE = "message.tinkersnewlife.dragon_staff.";
    private DragonManualStudy() {}

    public static void use(Player entity, InteractionHand hand, ItemStack page) {
        if (!(entity instanceof ServerPlayer player) || player instanceof FakePlayer || player.isSpectator()
                || !com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isIceAndFire()
                || !player.isAlive() || page.isEmpty() || STUDIES.containsKey(player.getUUID())) return;
        // Learned players can replay the demonstration without consuming a fragment.
        var level = player.serverLevel();
        STUDIES.put(player.getUUID(), new Study(level, hand, page, level.getGameTime() + DURATION));
        sync(player, DURATION);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || STUDIES.isEmpty()) return;
        var tasks = STUDIES.entrySet().iterator();
        while (tasks.hasNext()) {
            var entry = tasks.next();
            var study = entry.getValue();
            var player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.serverLevel() != study.world || !player.isAlive() || player.isSpectator()
                    || player.getItemInHand(study.hand) != study.page || study.page.isEmpty()) {
                tasks.remove();
                if (player != null) sync(player, 0);
                continue;
            }
            if (study.world.getGameTime() < study.end) continue;
            tasks.remove();
            if (FlyingSwordUnlock.unlock(player, FlyingSwordUnlock.Manual.DRAGON_STAFF)) {
                if (!player.getAbilities().instabuild) study.page.shrink(1);
                player.displayClientMessage(Component.translatable(MESSAGE + "unlocked"), true);
                player.sendSystemMessage(Component.translatable(MESSAGE + "anvil_hint"));
            }
        }
    }

    private static void sync(ServerPlayer player, int duration) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView(player.getId(), duration));
    }

    private static final net.minecraft.resources.ResourceLocation FIRST_DRAGON = TinkersNewlife.prefix("achievements/dragon_taming_start");

    @SubscribeEvent
    public static void onAnvilOpened(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open event) {
        if (!com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isIceAndFire()
                || !(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer || player.isSpectator()
                || !FlyingSwordUnlock.canTameDragons(player)
                || !(event.getContainer() instanceof slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu menu)) return;
        if (slimeknights.tconstruct.library.tools.layout.StationSlotLayoutLoader.getInstance()
                .get(TinkersNewlife.prefix("dragon_staff")) == slimeknights.tconstruct.library.tools.layout.StationSlotLayout.EMPTY) return;
        for (var slot : menu.slots) {
            if (!(slot.container instanceof slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity station)) continue;
            var block = station.getBlockState().getBlock();
            if (block != slimeknights.tconstruct.tables.TinkerTables.tinkersAnvil.get()
                    && block != slimeknights.tconstruct.tables.TinkerTables.scorchedAnvil.get()) return;
            var advancement = player.serverLevel().getServer().getAdvancements().getAdvancement(FIRST_DRAGON);
            if (advancement != null) player.getAdvancements().award(advancement, "unlock");
            return;
        }
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { STUDIES.clear(); }
}
