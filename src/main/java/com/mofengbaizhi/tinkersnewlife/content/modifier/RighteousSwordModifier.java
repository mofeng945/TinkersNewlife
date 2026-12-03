package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordCuriosHandler;
import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFormation;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
        int rank = Math.max(level(player.getMainHandItem()), level(player.getOffhandItem()));
        rank = Math.max(rank, level(FlyingSwordCuriosHandler.equippedSwordOf(player)));
        if (rank <= 0 || player.getRandom().nextInt(5) >= rank) return false;
        var sparkle = new DustParticleOptions(new Vector3f(1f, .74f, .24f), 1.1f);
        level.sendParticles(sparkle, point.x, point.y, point.z, 12, .23, .23, .23, .025);
        return true;
    }
}
