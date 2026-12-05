package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import io.redspace.ironsspellbooks.item.weapons.StaffItem;
import io.redspace.ironsspellbooks.render.animation.AnimationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class LivingFurnaceCastAnimation {
    private static final ResourceLocation BARE = id("living_furnace_bare");
    private static final ResourceLocation RIGHT = id("living_furnace_staff_right");
    private static final ResourceLocation LEFT = id("living_furnace_staff_left");

    private LivingFurnaceCastAnimation() {}

    static void play(Player player) {
        HumanoidArm held = isStaff(player.getMainHandItem()) ? player.getMainArm()
                : isStaff(player.getOffhandItem()) ? player.getMainArm().getOpposite() : null;
        AnimationHelper.animatePlayerStart(player, held == null ? BARE : held == HumanoidArm.RIGHT ? RIGHT : LEFT);
    }

    private static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof StaffItem || stack.getItem() instanceof ModularStaffItem;
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(TinkersNewlife.MOD_ID, path);
    }
}
