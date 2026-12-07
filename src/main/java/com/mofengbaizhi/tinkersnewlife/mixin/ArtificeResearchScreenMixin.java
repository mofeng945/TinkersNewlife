package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceLocation;
import com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeManuscriptItem;
import com.mofengbaizhi.tinkersnewlife.client.screen.ArtificeResearchLayout;
import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.ArtificeSchool;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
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
    @Unique private int tnl$extraNodes;
    @Shadow @org.spongepowered.asm.mixin.Final private static ResourceLocation WINDOW_LOCATION;
    @Shadow @org.spongepowered.asm.mixin.Final private static ResourceLocation FRAME_LOCATION;
    @Unique private static final ResourceLocation TNL_WINDOW = TinkersNewlife.prefix("textures/gui/artifice_research/window.png");
    @Unique private static final ResourceLocation TNL_FRAME = TinkersNewlife.prefix("textures/gui/artifice_research/spell_frame.png");
    @Shadow @org.spongepowered.asm.mixin.Final private static ResourceLocation WINDOW_LOCATION;
    @Shadow @org.spongepowered.asm.mixin.Final private static ResourceLocation FRAME_LOCATION;
    @Unique private static final ResourceLocation TNL_WINDOW = TinkersNewlife.prefix("textures/gui/artifice_research/window.png");
    @Unique private static final ResourceLocation TNL_FRAME = TinkersNewlife.prefix("textures/gui/artifice_research/spell_frame.png");
    @Shadow private int leftPos;
    @Shadow private int topPos;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void tnl$rememberManuscript(Component title, InteractionHand hand, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        tnl$artifice = player != null && player.getItemInHand(hand).getItem() instanceof ArtificeManuscriptItem;
    }

    @ModifyArg(method = {"init", "m_7856_"}, index = 0, require = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Predicate<AbstractSpell> tnl$selectSchool(Predicate<AbstractSpell> original) {
        return tnl$artifice ? spell -> ArtificeSchool.ID.equals(spell.getSchoolType().getId()) : original;
    }

    @Inject(method = {"init", "m_7856_"}, at = @At("HEAD"), require = 1)
    private void tnl$resetLayout(CallbackInfo ci) {
        tnl$extraNodes = 0;
    }

    @ModifyArgs(method = {"init", "m_7856_"}, require = 1,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/gui/EldritchResearchScreen$SpellNode;<init>(Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;II)V"))
    private void tnl$positionNode(Args args) {
        if (!tnl$artifice) return;
        AbstractSpell spell = args.get(0);
        var node = ArtificeResearchLayout.position(spell.getSpellResource());
        if (node == null) node = ArtificeResearchLayout.extension(tnl$extraNodes++);
        args.set(1, leftPos + node.x() - 8);
        args.set(2, topPos + node.y() - 8);
    }

    @Redirect(method = {"render", "m_88315_", "drawNode", "handleConnections"}, require = 1,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;isLearned(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean tnl$isUnlocked(AbstractSpell spell, Player player) {
        return (tnl$artifice && !spell.requiresLearning()) || spell.isLearned(player);
    }

    @Redirect(method = "buildTooltip", require = 1,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;isLearned(Lnet/minecraft/world/entity/player/Player;)Z"))
    private static boolean tnl$tooltipUnlocked(AbstractSpell spell, Player player) {
        return (!spell.requiresLearning() && ArtificeSchool.ID.equals(spell.getSchoolType().getId()))
                || spell.isLearned(player);
    }

    @Redirect(method = {"render", "m_88315_"}, require = 1,
            at = @At(value = "FIELD", target = "Lio/redspace/ironsspellbooks/gui/EldritchResearchScreen;WINDOW_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation tnl$windowTexture() {
        return tnl$artifice ? TNL_WINDOW : WINDOW_LOCATION;
    }

    @Redirect(method = "drawNode", require = 1,
            at = @At(value = "FIELD", target = "Lio/redspace/ironsspellbooks/gui/EldritchResearchScreen;FRAME_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation tnl$nodeTexture() {
        return tnl$artifice ? TNL_FRAME : FRAME_LOCATION;
    }

    @Redirect(method = "buildTooltip", require = 1,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;isLearned(Lnet/minecraft/world/entity/player/Player;)Z"))
    private static boolean tnl$tooltipUnlocked(AbstractSpell spell, Player player) {
        return (!spell.requiresLearning() && ArtificeSchool.ID.equals(spell.getSchoolType().getId()))
                || spell.isLearned(player);
    }

    @Redirect(method = {"render", "m_88315_"}, require = 1,
            at = @At(value = "FIELD", target = "Lio/redspace/ironsspellbooks/gui/EldritchResearchScreen;WINDOW_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation tnl$windowTexture() {
        return tnl$artifice ? TNL_WINDOW : WINDOW_LOCATION;
    }

    @Redirect(method = "drawNode", require = 1,
            at = @At(value = "FIELD", target = "Lio/redspace/ironsspellbooks/gui/EldritchResearchScreen;FRAME_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation tnl$nodeTexture() {
        return tnl$artifice ? TNL_FRAME : FRAME_LOCATION;
    }

    @Redirect(method = {"mouseClicked(DDI)Z", "m_6375_(DDI)Z"}, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/registries/RegistryObject;get()Ljava/lang/Object;"))
    private Object tnl$expectedManuscript(RegistryObject<?> eldritchManuscript) {
        return tnl$artifice ? ModItems.ARTIFICE_MANUSCRIPT.get() : eldritchManuscript.get();
    }
}
