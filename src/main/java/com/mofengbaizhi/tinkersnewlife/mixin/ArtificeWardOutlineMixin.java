package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.ArtificeWardRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
abstract class ArtificeWardOutlineMixin {
    @Redirect(method = {"renderLevel", "m_109599_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z"),
            remap = false)
    private boolean tnl$showWardOutline(net.minecraft.client.Minecraft minecraft, Entity entity) {
        return entity instanceof Player player && ArtificeWardRenderer.isProtected(player)
                || minecraft.shouldEntityAppearGlowing(entity);
    }

    @Redirect(method = {"m_109599_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;m_91314_(Lnet/minecraft/world/entity/Entity;)Z"),
            remap = false)
    private boolean tnl$showWardOutlineSrg(net.minecraft.client.Minecraft minecraft, Entity entity) {
        return tnl$showWardOutline(minecraft, entity);
    }

    @Redirect(method = {"renderLevel", "m_109599_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"), remap = false)
    private int tnl$wardOutlineColor(Entity entity) {
        return entity instanceof Player player && ArtificeWardRenderer.isProtected(player)
                ? 0xFFCC55 : entity.getTeamColor();
    }

    @Redirect(method = "m_109599_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;m_19876_()I"), remap = false)
    private int tnl$wardOutlineColorSrg(Entity entity) {
        return tnl$wardOutlineColor(entity);
    }
}
