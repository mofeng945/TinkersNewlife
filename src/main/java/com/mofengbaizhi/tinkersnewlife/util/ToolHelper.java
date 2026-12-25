package com.mofengbaizhi.tinkersnewlife.util;


import com.mofengbaizhi.starall_lib.api.combat.ToolResolver;
import com.mofengbaizhi.tinkersnewlife.content.curse.CursePowerHelper;
import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;

/**
 * 匠魂工具安全操作辅助类
 */
public final class ToolHelper {

    private ToolHelper() {}

    private static final ToolResolver<ToolStack, ModifierId> COMBAT = new ToolResolver<>() {
        @Override protected ToolStack decode(ItemStack stack) { return getToolStack(stack); }
        @Override protected boolean broken(ToolStack tool) { return tool.isBroken(); }
        @Override protected boolean usable(ToolStack tool) { return !tool.getStats().getContainedStats().isEmpty(); }
        @Override protected int level(ToolStack tool, ModifierId id) { return getActiveModifierLevel(tool, id); }
        @Override protected ItemStack weapon(Projectile projectile, Player shooter) {
            return ProjectileWeaponHelper.getProjectileWeapon(projectile, shooter);
        }
        @Override protected ItemStack fallback(Player player) { return CursePowerHelper.findEquippedCurseCore(player); }
        @Override protected boolean secondary(DamageSource source) { return isTinkersSecondaryDamage(source); }
        @Override protected java.util.List<ToolStack> snapshot(DamageSource source) {
            return source instanceof VirtualToolHit strike ? strike.tools() : null;
        }
        @Override protected ItemStack special(DamageSource source) {
            return source.getDirectEntity() instanceof YoYoEntity yoYo ? yoYo.getAttackStack() : null;
        }
    };

    public interface VirtualToolHit {
        java.util.List<ToolStack> tools();
    }

    @Nullable
    public static ToolStack getToolStack(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (!(stack.getItem() instanceof IModifiable)) return null;
        return ToolStack.from(stack);
    }

    public static int getActiveModifierLevel(@Nullable IToolStackView tool, ModifierId id) {
        if (tool == null || id == null) return 0;
        if (tool.isBroken()) return 0;
        return tool.getModifierLevel(id);
    }

    public static int getModifierLevelIgnoringBroken(@Nullable IToolStackView tool, ModifierId id) {
        if (tool == null || id == null) return 0;
        return tool.getModifierLevel(id);
    }

    public static boolean isTinkersSecondaryDamage(DamageSource source) {
        ResourceLocation id = source.typeHolder().unwrapKey()
                .map(key -> key.location()).orElse(null);
        return id != null && "tconstruct".equals(id.getNamespace());
    }

    @Nullable public static ToolStack getCombatTool(DamageSource source, Player player) {
        return COMBAT.resolve(source, player);
    }

    @Nullable public static ToolStack getCombatTool(Projectile projectile, Player player) {
        return COMBAT.resolve(projectile, player);
    }

    @Nullable public static ToolStack getCombatToolWith(DamageSource source, LivingEntity attacker, ModifierId... ids) {
        return COMBAT.matching(source, attacker, ids);
    }

    @Nullable public static ToolStack getCombatToolWith(Projectile projectile, LivingEntity attacker, ModifierId... ids) {
        return COMBAT.matching(projectile, attacker, ids);
    }

    /** Keep the primary tool when neither it nor the equipped core has a requested modifier. */
    @Nullable public static ToolStack getToolWithModifier(Player player, ToolStack primary, ModifierId... ids) {
        return COMBAT.prefer(player, primary, ids);
    }
}
