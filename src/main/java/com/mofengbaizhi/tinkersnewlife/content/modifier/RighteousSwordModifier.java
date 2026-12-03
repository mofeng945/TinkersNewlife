package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import slimeknights.tconstruct.library.modifiers.Modifier;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class RighteousSwordModifier extends Modifier {
    public static int level(ItemStack stack) {
        return FlyingSwordFormation.isSword(stack)
                ? Math.min(5, ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(stack), Modifiers.RIGHTEOUS_SWORD.getId()))
                : 0;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player)
                || event.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT) return;
        if (tryBlock(player, event.getProjectile())) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
            event.getProjectile().discard();
        }
    }

    public static boolean tryBlock(Player player, Projectile projectile) {
        if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()
                || projectile.getOwner() == player) return false;
        ItemStack sword = player.getMainHandItem();
        var source = FlyingSwordGuardView.Source.MAIN_HAND;
        ItemStack offhand = player.getOffhandItem();
        if (level(offhand) > level(sword)) {
            sword = offhand;
            source = FlyingSwordGuardView.Source.OFF_HAND;
        }
        ItemStack equipped = FlyingSwordCuriosHandler.equippedSwordOf(player);
        if (level(equipped) > level(sword)) {
            sword = equipped;
            source = FlyingSwordGuardView.Source.CURIO;
        }
        int rank = level(sword);
        if (rank <= 0 || player.getRandom().nextInt(5) >= rank) return false;

        var bounds = player.getBoundingBox().inflate(.20);
        Vec3 start = projectile.position();
        Vec3 velocity = projectile.getDeltaMovement();
        Vec3 incoming = velocity.normalize();
        if (incoming.lengthSqr() < 1.0e-6) incoming = bounds.getCenter().subtract(start).normalize();
        if (incoming.lengthSqr() < 1.0e-6) incoming = player.getLookAngle().scale(-1);
        Vec3 outward = incoming.scale(-1);
        // Some vanilla projectiles report only the entity, whose position is at its feet.
        // Reconstruct the entry point on the incoming ray against the expanded hitbox.
        Vec3 entryStart = bounds.contains(start) ? start.add(outward.scale(3)) : start;
        Vec3 end = start.add(incoming.scale(Math.max(2, velocity.length() + 1)));
        Vec3 nearest = start.add(incoming.scale(Math.max(0, bounds.getCenter().subtract(start).dot(incoming))));
        Vec3 guard = bounds.clip(entryStart, end).orElse(nearest);
        Vec3 blade = outward.cross(new Vec3(0, 1, 0)).normalize();
        if (blade.lengthSqr() < 1.0e-6) blade = new Vec3(1, 0, 0);
        blade = blade.add(blade.cross(outward).normalize().scale(.55)).normalize();
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new FlyingSwordGuardView(player.getId(), source, guard, blade));

        level.playSound(null, guard.x, guard.y, guard.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, .95f, 1.35f);
        level.playSound(null, guard.x, guard.y, guard.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, .30f, 1.2f);
        return true;
    }
}
