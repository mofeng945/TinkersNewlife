package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import org.joml.Vector3f;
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
        if (tryBlock(player, event.getProjectile(), hit.getLocation())) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
            event.getProjectile().discard();
        }
    }

    public static boolean tryBlock(Player player, Projectile projectile, Vec3 point) {
        if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()
                || projectile.getOwner() == player) return false;
        ItemStack sword = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();
        if (level(offhand) > level(sword)) sword = offhand;
        ItemStack equipped = FlyingSwordCuriosHandler.equippedSwordOf(player);
        if (level(equipped) > level(sword)) sword = equipped;
        int rank = level(sword);
        if (rank <= 0 || player.getRandom().nextInt(5) >= rank) return false;

        Vec3 torso = player.getBoundingBox().getCenter();
        Vec3 outward = projectile.getDeltaMovement().normalize().scale(-1);
        if (outward.lengthSqr() < 1.0e-6) outward = point.subtract(torso).normalize();
        if (outward.lengthSqr() < 1.0e-6) outward = player.getLookAngle();
        Vec3 guard = point.add(outward.scale(.35 + Math.max(0, .38 - point.subtract(torso).dot(outward))));
        Vec3 blade = outward.cross(new Vec3(0, 1, 0)).normalize();
        if (blade.lengthSqr() < 1.0e-6) blade = new Vec3(1, 0, 0);
        blade = blade.add(blade.cross(outward).normalize().scale(.55)).normalize();
        TinkersNewlife.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new FlyingSwordGuardView(sword.copy(), guard, blade));

        var sparkle = new DustParticleOptions(new Vector3f(1f, .74f, .24f), 1.1f);
        level.sendParticles(sparkle, guard.x, guard.y, guard.z, 14, .16, .16, .16, .06);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, guard.x, guard.y, guard.z, 12, .10, .10, .10, .16);
        level.playSound(null, guard.x, guard.y, guard.z, SoundEvents.ANVIL_HIT, SoundSource.PLAYERS, .68f, 1.45f);
        return true;
    }
}
