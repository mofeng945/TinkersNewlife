package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.util.UUID;

/** Server-authoritative, single-strike sortie of the sword in the feet curio slot. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class FlyingSwordFollowUp {
    private static final ResourceLocation SWORD_ID = TinkersNewlife.prefix("heart_sword_id");
    private static final ResourceLocation SORTIE_ID = TinkersNewlife.prefix("heart_sword_sortie");

    private FlyingSwordFollowUp() {}

    public static boolean isFlying(Player player) {
        return FlyingSwordFlight.isActive(player) || player.getAbilities().flying || player.isFallFlying();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || isFlying(player)
                || player.isSpectator() || !player.isAlive()
                || !(event.getTarget() instanceof LivingEntity target) || !target.isAlive()
                || !target.isAttackable() || target == player || player.isAlliedTo(target)
                || com.mofengbaizhi.tinkersnewlife.content.entity.PuppetUtil.isAllyOf(target, player)
                || (target instanceof Player other && !player.canHarmPlayer(other))) return;
        ItemStack stack = FlyingSwordCuriosHandler.feetSwordOf(player);
        var tool = ToolHelper.getToolStack(stack);
        if (ToolHelper.getActiveModifierLevel(tool, Modifiers.SWORD_FOLLOW_HEART.getId()) <= 0) return;
        var active = player.level().getEntitiesOfClass(FlyingSwordEntity.class,
                player.getBoundingBox().inflate(96), sword -> sword.isAlive() && player.equals(sword.getOwner()));
        if (active.size() >= FlyingSwordItem.MAX_ACTIVE_SWORDS
                || active.stream().anyMatch(sword -> sword.isFollowUpFor(player))) return;

        if (tool.getPersistentData().getString(SWORD_ID).isEmpty()) {
            tool.getPersistentData().putString(SWORD_ID, UUID.randomUUID().toString());
        }
        // A fresh token also invalidates an earlier sortie left in an unloaded or distant chunk.
        tool.getPersistentData().putString(SORTIE_ID, UUID.randomUUID().toString());
        tool.updateStack(stack);
        float damage = tool.getStats().get(ToolStats.ATTACK_DAMAGE) * .6f;
        var sword = new FlyingSwordEntity(player.level(), player, damage, stack);
        // Match the idle sword's back position so the visible sword leaves its attachment.
        double yaw = Math.toRadians(player.yBodyRot);
        double hover = Math.sin(player.level().getGameTime() * .12) * .10;
        sword.setPos(player.getX() + Math.sin(yaw) * .62, player.getY() + .98 + hover,
                player.getZ() - Math.cos(yaw) * .62);
        Vec3 backward = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        sword.setLaunchDirection(backward);
        sword.setFollowUpTarget(target);
        sword.setDeltaMovement(launchPosition(player, backward, 1).subtract(sword.position()));
        if (player.level().addFreshEntity(sword)) {
            ToolDamageUtil.damage(tool, 1, player, stack);
            tool.updateStack(stack);
            // Publish the post-cost stack as well, including broken state and modifier absorption.
            sword.setItemStack(stack);
        }
    }

    public static boolean canContinue(Player player, ItemStack launched) {
        if (isFlying(player)) return false;
        var equipped = ToolHelper.getToolStack(FlyingSwordCuriosHandler.feetSwordOf(player));
        var original = ToolHelper.getToolStack(launched);
        return original != null
                && ToolHelper.getActiveModifierLevel(equipped, Modifiers.SWORD_FOLLOW_HEART.getId()) > 0
                && !original.getPersistentData().getString(SWORD_ID).isEmpty()
                && original.getPersistentData().getString(SWORD_ID).equals(equipped.getPersistentData().getString(SWORD_ID))
                && !original.getPersistentData().getString(SORTIE_ID).isEmpty()
                && original.getPersistentData().getString(SORTIE_ID).equals(equipped.getPersistentData().getString(SORTIE_ID));
    }

    /** Rise behind the shoulders, then cross above the head before target guidance begins. */
    public static Vec3 launchPosition(Player owner, Vec3 backward, int age) {
        double rise = Math.max(0, Math.min(1, age / 5.0));
        rise = rise * rise * (3 - 2 * rise);
        double advance = Math.max(0, Math.min(1, (age - 5) / 6.0));
        advance = advance * advance * (3 - 2 * advance);
        double distance = .62 + .43 * rise - 2.55 * advance;
        double hover = Math.sin((owner.level().getGameTime() - age) * .12) * .10;
        double height = (.98 + hover) * (1 - rise) + (owner.getBbHeight() + .85) * rise;
        return owner.position().add(backward.scale(distance)).add(0, height, 0);
    }

    public static Vec3 avoidOwner(Player owner, Vec3 position, Vec3 velocity) {
        if (owner.getBoundingBox().inflate(.65, .45, .65).clip(position, position.add(velocity)).isPresent()) {
            return new Vec3(0, Math.max(.35, velocity.length()), 0);
        }
        return velocity;
    }
}
