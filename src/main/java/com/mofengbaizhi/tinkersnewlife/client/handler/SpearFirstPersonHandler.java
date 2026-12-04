package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.SpearChargeAnimation;
import com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** First-person right-click pose. Vanilla still renders the hand and the tool. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SpearFirstPersonHandler {
    private static LocalPlayer feedbackPlayer;
    private static ItemStack feedbackItem = ItemStack.EMPTY;
    private static int feedbackTick;

    private SpearFirstPersonHandler() {}

    public static void recordChargeHit() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof SpearItem)) return;
        feedbackPlayer = player;
        feedbackItem = player.getUseItem();
        feedbackTick = player.tickCount;
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onAttackInput(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isAttack() || player == null || !(player.getMainHandItem().getItem() instanceof SpearItem)) return;
        if (player.isUsingItem() || player.getAttackStrengthScale(0f) < 1f
                || player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem())) {
            event.setSwingHand(false);
            event.setCanceled(true);
        } else {
            SpearChargeAnimation.beginLocalJab(player);
            if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.ENTITY) {
                player.playSound(com.mofengbaizhi.tinkersnewlife.content.ModSounds.SPEAR_ATTACK.get(), 1F, 1F);
            }
            if (minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.MISS
                    && ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(player.getMainHandItem()),
                            Modifiers.LUNGE.getId()) > 0) {
                TinkersNewlife.CHANNEL.sendToServer(new PacketSpearLunge());
            }
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SpearItem)) return;
        float progress = SpearChargeAnimation.jabProgress(player, event.getPartialTick());
        boolean using = player.isUsingItem() && player.getUsedItemHand() == event.getHand();
        boolean jabbing = event.getHand() == InteractionHand.MAIN_HAND
                && !player.isUsingItem() && progress > 0 && progress < 1;
        if (!using && !jabbing) return;

        event.setCanceled(true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean left = arm == HumanoidArm.LEFT;
        var context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            float equip = using ? 0F : event.getEquipProgress();
            pose.translate(left ? -.56F : .56F, -.52F - .6F * equip, -.72);
            if (using) {
                float time = stack.getUseDuration() - (player.getUseItemRemainingTicks() - event.getPartialTick() + 1F);
                float feedbackAge = player == feedbackPlayer && player.getUseItem() == feedbackItem
                        ? player.tickCount - feedbackTick + event.getPartialTick() : Float.POSITIVE_INFINITY;
                if (feedbackAge > time) feedbackAge = Float.POSITIVE_INFINITY;
                SpearChargeAnimation.firstPersonUse(pose, Math.max(0F, time), arm, feedbackAge);
            } else {
                SpearChargeAnimation.nativeFirstPersonJab(pose, progress, arm);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, context, left, pose,
                    event.getMultiBufferSource(), player.level(), event.getPackedLight(),
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, player.getId() + context.ordinal());
        } finally {
            pose.popPose();
        }
    }
}
