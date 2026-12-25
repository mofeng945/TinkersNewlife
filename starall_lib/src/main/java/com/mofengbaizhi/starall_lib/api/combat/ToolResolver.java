package com.mofengbaizhi.starall_lib.api.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import javax.annotation.Nullable;

/** Resolve weapon provenance without depending on a tool framework. Null means no applicable weapon. */
public abstract class ToolResolver<T, M> {
    protected abstract T decode(ItemStack stack);
    protected abstract boolean broken(T tool);
    protected abstract boolean usable(T tool);
    protected abstract int level(T tool, M modifier);
    protected abstract ItemStack weapon(Projectile projectile, Player shooter);
    protected abstract ItemStack fallback(Player player);
    protected abstract boolean secondary(DamageSource source);
    /** Null selects normal routing. An empty snapshot explicitly suppresses fallback. */
    @Nullable protected List<T> snapshot(DamageSource source) { return null; }
    @Nullable protected ItemStack special(DamageSource source) { return null; }

    private T valid(ItemStack stack) {
        T tool = decode(stack);
        return tool != null && !broken(tool) && usable(tool) ? tool : null;
    }

    public final T resolve(Projectile projectile, Player player) {
        ItemStack stack = weapon(projectile, player);
        return valid(stack.isEmpty() ? player.getMainHandItem() : stack);
    }

    private T direct(DamageSource source, Player player) {
        if (source.getDirectEntity() instanceof Projectile projectile) return resolve(projectile, player);
        ItemStack special = special(source);
        if (special != null) return valid(special);
        if (source.getDirectEntity() != player || secondary(source)) return null;
        return valid(player.getMainHandItem());
    }

    public final T resolve(DamageSource source, Player player) {
        List<T> tools = snapshot(source);
        if (tools == null) return direct(source, player);
        for (T tool : tools) if (!broken(tool)) return tool;
        return null;
    }

    public final T matching(DamageSource source, LivingEntity attacker, M[] ids) {
        if (attacker == null) return null;
        List<T> tools = snapshot(source);
        if (tools != null) {
            for (T tool : tools) if (!broken(tool) && hasAny(tool, ids)) return tool;
            return null;
        }
        return attacker instanceof Player player ? prefer(player, direct(source, player), ids) : held(attacker, ids);
    }

    public final T matching(Projectile projectile, LivingEntity attacker, M[] ids) {
        if (attacker == null) return null;
        return attacker instanceof Player player ? prefer(player, resolve(projectile, player), ids) : held(attacker, ids);
    }

    private T held(LivingEntity attacker, M[] ids) {
        T tool = valid(attacker.getMainHandItem());
        return hasAny(tool, ids) ? tool : null;
    }

    public final T prefer(Player player, T primary, M[] ids) {
        if (hasAny(primary, ids)) return primary;
        ItemStack stack = fallback(player);
        if (stack.isEmpty()) return primary;
        T other = valid(stack);
        return hasAny(other, ids) ? other : primary;
    }

    private boolean hasAny(T tool, M[] ids) {
        if (tool == null) return false;
        for (M id : ids) if (level(tool, id) > 0) return true;
        return false;
    }
}
