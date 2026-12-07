package com.mofengbaizhi.tinkersnewlife.content.unlock;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.ArtificeSchool;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.network.OpenEldritchScreenPacket;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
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
        openResearch(player, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        openResearch(player, context.getHand());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private static void openResearch(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            boolean hasArtificeSpell = SpellRegistry.getEnabledSpells().stream()
                    .anyMatch(spell -> ArtificeSchool.ID.equals(spell.getSchoolType().getId()));
            if (hasArtificeSpell) {
                PacketDistributor.sendToPlayer(serverPlayer, new OpenEldritchScreenPacket(hand));
            } else {
                player.displayClientMessage(Component.translatable("message.tinkersnewlife.artifice.no_unlearned_spells"), true);
            }
        }
    }
}
