package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeManuscriptItem;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LearnableArtificeSpell;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.registries.RegistryObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.gui.EldritchResearchScreen", remap = false)
abstract class ArtificeResearchScreenMixin {
    @Unique private boolean tnl$artifice;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void tnl$rememberManuscript(Component title, InteractionHand hand, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        tnl$artifice = player != null && player.getItemInHand(hand).getItem() instanceof ArtificeManuscriptItem;
    }

    @ModifyArg(method = "init", index = 0, require = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Predicate<AbstractSpell> tnl$selectSchool(Predicate<AbstractSpell> original) {
        return tnl$artifice ? spell -> spell instanceof LearnableArtificeSpell : original;
    }

    @Redirect(method = {"mouseClicked(DDI)Z", "m_6375_(DDI)Z"}, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/registries/RegistryObject;get()Ljava/lang/Object;"))
    private Object tnl$expectedManuscript(RegistryObject<?> eldritchManuscript) {
        return tnl$artifice ? ModItems.ARTIFICE_MANUSCRIPT.get() : eldritchManuscript.get();
    }
}
