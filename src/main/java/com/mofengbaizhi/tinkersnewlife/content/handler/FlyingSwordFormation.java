package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Shared, centered fan geometry for idle swords and their departure paths. */
public final class FlyingSwordFormation {
    public static final int MAX_LEVEL = 5;

    private FlyingSwordFormation() {}

    public static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof FlyingSwordItem;
    }

    public static int heldCount(Player player) {
        return (isSword(player.getMainHandItem()) ? 1 : 0) + (isSword(player.getOffhandItem()) ? 1 : 0);
    }

    public static int heldIndex(Player player, InteractionHand hand, boolean equippedOnBack) {
        return (equippedOnBack ? 1 : 0)
                + (hand == InteractionHand.OFF_HAND && isSword(player.getMainHandItem()) ? 1 : 0);
    }

    public static Vec3 worldOffset(Vec3 offset, float yaw) {
        return offset.yRot((float) Math.toRadians(-yaw));
    }

    public static int level(ItemStack sword) {
        return Math.min(MAX_LEVEL, ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(sword),
                Modifiers.SWORD_FOLLOW_HEART.getId()));
    }

    public static int baseIndex(int level) {
        return (level + 1) / 2;
    }

    public static int phantomIndex(int phantom, int level) {
        return phantom < baseIndex(level) ? phantom : phantom + 1;
    }

    public static float bank(int index, int count) {
        return (float) (-(index - (count - 1) * .5) * 18);
    }

    public static Vec3 offset(int index, int count, double time) {
        double angle = Math.toRadians(bank(index, count));
        double hover = Math.sin(time * .12) * .10;
        return new Vec3(-Math.sin(angle) * 1.15, .98 + hover + (Math.cos(angle) - 1) * .45, -.62);
    }
}
