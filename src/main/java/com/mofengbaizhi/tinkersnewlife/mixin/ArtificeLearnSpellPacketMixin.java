package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeLearning;
import com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeManuscriptItem;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LearnableArtificeSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.network.spells.LearnSpellPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.concurrent.CompletableFuture;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.network.spells.LearnSpellPacket", remap = false)
abstract class ArtificeLearnSpellPacketMixin {
    @Shadow @Final private byte hand;
    @Shadow @Final private String spell;

    @Redirect(method = "handle", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/network/NetworkEvent$Context;enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> tnl$validateManuscript(NetworkEvent.Context context, Runnable original) {
        return context.enqueueWork(() -> {
            var player = context.getSender();
            var id = ResourceLocation.tryParse(spell);
            if (player == null || id == null) return;

            var held = player.getItemInHand(LearnSpellPacket.byteToHand(hand));
            var requested = SpellRegistry.getSpell(id);
            // Both directions matter: an Eldritch manuscript cannot teach an Artifice spell.
            if (requested instanceof LearnableArtificeSpell || held.getItem() instanceof ArtificeManuscriptItem) {
                ArtificeLearning.learnFromManuscript(player, held, requested);
            } else {
                original.run();
            }
        });
    }
}
