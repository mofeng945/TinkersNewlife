package com.mofengbaizhi.starall_lib.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Predicate;

/** Capture the firing stack before the shooter switches hands. Keys belong to the caller. */
public final class ProjectileWeapons {
    private ProjectileWeapons() {}

    // Some modded projectiles expose their own weapon through public accessors.
    private static final ClassValue<List<Method>> ACCESSORS = new ClassValue<>() {
        @Override protected List<Method> computeValue(Class<?> type) {
            List<Method> methods = new ArrayList<>(2);
            for (String name : List.of("getPickupItem", "getItem")) {
                try {
                    methods.add(type.getMethod(name));
                } catch (NoSuchMethodException | SecurityException ignored) {
                    // Optional accessor.
                }
            }
            return List.copyOf(methods);
        }
    };

    public static void remember(Projectile projectile, String key, ItemStack weapon) {
        projectile.getPersistentData().put(key, weapon.save(new CompoundTag()));
    }

    /** A saved weapon wins. The predicate only filters stacks supplied by projectile accessors. */
    public static ItemStack resolve(Projectile projectile, LivingEntity shooter, String key,
                                    Predicate<ItemStack> acceptsProjectileStack) {
        CompoundTag data = projectile.getPersistentData();
        if (data.contains(key, Tag.TAG_COMPOUND)) {
            ItemStack saved = ItemStack.of(data.getCompound(key));
            if (!saved.isEmpty()) return saved;
        }
        for (Method method : ACCESSORS.get(projectile.getClass())) {
            try {
                if (method.invoke(projectile) instanceof ItemStack stack && !stack.isEmpty()
                        && acceptsProjectileStack.test(stack)) return stack;
            } catch (ReflectiveOperationException ignored) {
                // Try the next accessor, then the shooter's hands.
            }
        }
        ItemStack main = shooter.getMainHandItem();
        if (!main.isEmpty()) return main;
        ItemStack off = shooter.getOffhandItem();
        return off.isEmpty() ? ItemStack.EMPTY : off;
    }
}
