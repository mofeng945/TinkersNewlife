package com.mofengbaizhi.starall_lib.api.attribute;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Adapt equipment stacks to any modifier framework. Broken pieces count only for presence. */
public abstract class ArmorTraits<T, M> {
    public record Counts(int first, int second, boolean present) {}
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    protected abstract T decode(ItemStack stack);
    protected abstract boolean broken(T piece);
    protected abstract int level(T piece, M modifier);

    public final Counts count(LivingEntity wearer, M first, M second) {
        int left = 0, right = 0;
        boolean present = false;
        for (EquipmentSlot slot : SLOTS) {
            T piece = decode(wearer.getItemBySlot(slot));
            if (piece == null) continue;
            present = true;
            if (broken(piece)) continue;
            if (level(piece, first) > 0) left++;
            if (level(piece, second) > 0) right++;
        }
        return new Counts(left, right, present);
    }

    public final boolean any(LivingEntity wearer, M modifier) {
        for (EquipmentSlot slot : SLOTS) {
            T piece = decode(wearer.getItemBySlot(slot));
            if (piece != null && !broken(piece) && level(piece, modifier) > 0) return true;
        }
        return false;
    }

    public final int total(LivingEntity wearer, M modifier) {
        int sum = 0;
        for (EquipmentSlot slot : SLOTS) {
            T piece = decode(wearer.getItemBySlot(slot));
            if (piece != null && !broken(piece)) sum += level(piece, modifier);
        }
        return sum;
    }
}
