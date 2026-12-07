package com.mofengbaizhi.tinkersnewlife.content.unlock;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LearnableArtificeSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.network.OpenEldritchScreenPacket;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class ArtificeManuscriptItem extends Item {
    public ArtificeManuscriptItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            boolean hasUnlearnedSpell = SpellRegistry.getEnabledSpells().stream()
                    .anyMatch(spell -> spell instanceof LearnableArtificeSpell && !spell.isLearned(player));
            if (hasUnlearnedSpell) {
                PacketDistributor.sendToPlayer(serverPlayer, new OpenEldritchScreenPacket(hand));
            } else {
                player.displayClientMessage(Component.translatable("message.tinkersnewlife.artifice.no_unlearned_spells"), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
