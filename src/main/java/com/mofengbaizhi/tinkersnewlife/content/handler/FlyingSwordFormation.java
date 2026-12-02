package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Shared, centered fan geometry for idle swords and their departure paths. */
public final class FlyingSwordFormation {
    public static final int MAX_LEVEL = 5;

    private FlyingSwordFormation() {}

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
