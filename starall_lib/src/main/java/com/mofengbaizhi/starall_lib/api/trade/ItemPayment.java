package com.mofengbaizhi.starall_lib.api.trade;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Inventory first, then offhand. All payment operations run on the server game thread. */
public final class ItemPayment {
    private ItemPayment() {}

    public static boolean pay(Player player, Item item, int amount) {
        if (amount < 0 || count(player, item) < amount) return false;
        consume(player, item, amount);
        return true;
    }

    public static int count(Player p, Item item) {
        int total = 0;
        for (ItemStack s : p.getInventory().items) {
            if (s.is(item)) total += s.getCount();
        }
        if (p.getOffhandItem().is(item)) total += p.getOffhandItem().getCount();
        return total;
    }

    /** Pay whole units using disjoint currencies in priority order. Validate all units before debiting. */
    public static boolean payUnits(Player buyer, int units, Item[] currencies, int[] prices) {
        if (units < 0 || currencies.length != prices.length) throw new IllegalArgumentException("Invalid payment");
        int[] debit = new int[currencies.length];
        var unique = new java.util.HashSet<Item>();
        for (int i = 0; i < currencies.length; i++) {
            if (prices[i] <= 0 || !unique.add(currencies[i])) throw new IllegalArgumentException("Invalid currency");
            int used = Math.min(units, count(buyer, currencies[i]) / prices[i]);
            units -= used;
            debit[i] = used * prices[i];
        }
        if (units > 0) return false;
        for (int i = 0; i < debit.length; i++) {
            if (debit[i] > 0) consume(buyer, currencies[i], debit[i]);
        }
        return true;
    }

    private static void consume(Player p, Item item, int amount) {
        for (ItemStack s : p.getInventory().items) {
            if (amount <= 0) break;
            if (s.is(item)) {
                int take = Math.min(amount, s.getCount());
                s.shrink(take);
                amount -= take;
            }
        }
        if (amount > 0) {
            ItemStack off = p.getOffhandItem();
            if (off.is(item)) {
                int take = Math.min(amount, off.getCount());
                off.shrink(take);
            }
        }
    }
}
