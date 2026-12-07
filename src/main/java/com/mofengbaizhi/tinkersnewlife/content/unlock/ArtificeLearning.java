package com.mofengbaizhi.tinkersnewlife.content.unlock;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.config.ModConfig;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LearnableArtificeSpell;
import com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class ArtificeLearning {
    private ArtificeLearning() {}

    public static void register(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener(ArtificeLearning::registerCommands);
        MinecraftForge.EVENT_BUS.addListener(ArtificeLearning::onLogin);
        modBus.addListener(ArtificeLearning::onConfigReload);
    }

    public static boolean learnFromManuscript(ServerPlayer player, ItemStack manuscript, AbstractSpell spell) {
        if (manuscript.isEmpty() || !(manuscript.getItem() instanceof ArtificeManuscriptItem)
                || !(spell instanceof LearnableArtificeSpell) || !spell.isEnabled() || spell.isLearned(player)) {
            return false;
        }
        MagicData.getPlayerMagicData(player).getSyncedData().learnSpell(spell);
        if (!player.getAbilities().instabuild) {
            manuscript.shrink(1);
        }
        return true;
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(TinkersNewlife.MOD_ID)
                .then(Commands.literal("artifice")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("learnall")
                                .executes(ctx -> learnAll(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> learnAll(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))));
    }

    private static int learnAll(CommandSourceStack source, ServerPlayer player) {
        var data = MagicData.getPlayerMagicData(player).getSyncedData();
        int learned = 0;
        for (AbstractSpell spell : SpellRegistry.REGISTRY.get().getValues()) {
            if (spell instanceof LearnableArtificeSpell && !data.isSpellLearned(spell)) {
                data.learnSpell(spell);
                learned++;
            }
        }
        int count = learned;
        source.sendSuccess(() -> Component.translatable("commands.tinkersnewlife.artifice.learnall", player.getDisplayName(), count), true);
        return count;
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketArtificeLearningConfig.send(player);
        }
    }

    private static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ModConfig.SPEC) {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> server.getPlayerList().getPlayers().forEach(PacketArtificeLearningConfig::send));
            }
        }
    }
}
