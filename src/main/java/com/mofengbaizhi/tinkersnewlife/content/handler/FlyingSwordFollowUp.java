package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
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

import java.util.ArrayList;
import java.util.UUID;

/** Each equipped sword's phantoms share one server-authoritative attack and return cycle. */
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
                || !(event.getTarget() instanceof LivingEntity target)
                || !FlyingSwordTargets.canAttack(player, target)) return;
        ItemStack stack = FlyingSwordCuriosHandler.equippedSwordOf(player);
        int level = FlyingSwordFormation.level(stack);
        if (level <= 0) return;
        var active = player.level().getEntitiesOfClass(FlyingSwordEntity.class,
                player.getBoundingBox().inflate(96), sword -> sword.isAlive() && sword.isFollowUpFor(player));
        if (!active.isEmpty()) return;
        var tool = ToolHelper.getToolStack(stack);
        com.mofengbaizhi.tinkersnewlife.content.modifier.DemonSwordModifier.markSource(tool);
        if (tool.getPersistentData().getString(SWORD_ID).isEmpty()) {
            tool.getPersistentData().putString(SWORD_ID, UUID.randomUUID().toString());
        }
        // A fresh group token invalidates an older cycle restored from a distant/unloaded chunk.
        tool.getPersistentData().putString(SORTIE_ID, UUID.randomUUID().toString());
        tool.updateStack(stack);
        float damage = tool.getStats().get(ToolStats.ATTACK_DAMAGE) * .6f;
        double yaw = Math.toRadians(player.yBodyRot);
        Vec3 backward = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        var launched = new ArrayList<FlyingSwordEntity>();
        boolean explosiveLaunched = false;
        for (int phantom = 0; phantom < level && !tool.isBroken(); phantom++) {
            var sword = new FlyingSwordEntity(player.level(), player, damage, stack);
            sword.setFollowUpFormation(phantom, level + 1);
            sword.setPos(launchPosition(player, backward, 0, phantom, level + 1));
            sword.setLaunchDirection(backward);
            sword.setFollowUpTarget(target);
            sword.beginFollowUp();
            sword.setDeltaMovement(Vec3.ZERO);
            boolean explosive = !explosiveLaunched && sword.rollSwordBurst(stack);
            if (player.level().addFreshEntity(sword)) {
                explosiveLaunched |= explosive;
                ToolDamageUtil.damage(tool, 1, player, stack);
                tool.updateStack(stack);
                launched.add(sword);
            }
        }
        // Every phantom carries the final real stack, including modifier absorption and broken state.
        for (var sword : launched) sword.setItemStack(stack);
    }

    public static boolean canContinue(Player player, ItemStack launched, int phantom) {
        if (isFlying(player)) return false;
        ItemStack stack = FlyingSwordCuriosHandler.equippedSwordOf(player);
        var equipped = ToolHelper.getToolStack(stack);
        var original = ToolHelper.getToolStack(launched);
        return original != null && phantom >= 0 && phantom < FlyingSwordFormation.level(stack)
                && !original.getPersistentData().getString(SWORD_ID).isEmpty()
                && original.getPersistentData().getString(SWORD_ID).equals(equipped.getPersistentData().getString(SWORD_ID))
                && !original.getPersistentData().getString(SORTIE_ID).isEmpty()
                && original.getPersistentData().getString(SORTIE_ID).equals(equipped.getPersistentData().getString(SORTIE_ID));
    }

    public static final int FAN_TICKS = 8;
    public static int departureTick(int phantom) { return FAN_TICKS + 3 + phantom * 4; }

    /** Expand first, hold the fan slot, then rise above the head and fly forward. */
    public static Vec3 launchPosition(Player owner, Vec3 backward, int age, int phantom, int count) {
        int launchAge = Math.max(0, age - departureTick(phantom));
        double spread = Math.max(0, Math.min(1, age / (double) FAN_TICKS));
        spread = spread * spread * (3 - 2 * spread);
        double rise = Math.max(0, Math.min(1, launchAge / 5.0));
        rise = rise * rise * (3 - 2 * rise);
        double advance = Math.max(0, Math.min(1, (launchAge - 5) / 6.0));
        advance = advance * advance * (3 - 2 * advance);
        double time = owner.level().getGameTime();
        Vec3 base = FlyingSwordFormation.offset(0, 1 + FlyingSwordFormation.heldCount(owner), time);
        Vec3 fanCenter = FlyingSwordFormation.offset(0, 1, time);
        Vec3 fan = FlyingSwordFormation.offset(FlyingSwordFormation.phantomIndex(phantom, count - 1), count, time)
                .add(base.subtract(fanCenter));
        Vec3 offset = base.lerp(fan, spread);
        double distance = -offset.z + .43 * rise - 2.55 * advance;
        double height = offset.y * (1 - rise) + (owner.getBbHeight() + .85) * rise;
        Vec3 right = new Vec3(-backward.z, 0, backward.x);
        return owner.position().add(backward.scale(distance)).add(right.scale(offset.x)).add(0, height, 0);
    }

    public static Vec3 avoidOwner(Player owner, Vec3 position, Vec3 velocity) {
        if (owner.getBoundingBox().inflate(.65, .45, .65).clip(position, position.add(velocity)).isPresent()) {
            return new Vec3(0, Math.max(.35, velocity.length()), 0);
        }
        return velocity;
    }
}
