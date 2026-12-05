package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.ModularStaffRenderer;
import com.mofengbaizhi.tinkersnewlife.content.goety.ModularStaffGoety;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class ModularStaffCastPose {
    private static final float EXTEND_TICKS = 5;
    private static final float RETRACT_TICKS = 7;
    private static LocalPlayer owner;
    private static InteractionHand castingHand;
    private static ItemStack castingStack = ItemStack.EMPTY;
    private static float started;
    private static float released = -1;
    private static float releaseAmount;

    private ModularStaffCastPose() {}

    public static boolean isCastingStaff(ItemStack stack) {
        return stack.getItem() instanceof ModularStaffItem
                && ModularStaffGoety.getMode(stack) == ModularStaffGoety.MODE_GOETY
                && stack.getUseAnimation() == UseAnim.CUSTOM;
    }

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (owner != player) {
            owner = player;
            castingStack = ItemStack.EMPTY;
        }
        if (player == null || event.isCanceled()) return;
        InteractionHand hand = event.getHand();
        ItemStack stack = event.getItemStack();
        float now = player.tickCount + event.getPartialTick();
        boolean using = player.isUsingItem() && player.getUsedItemHand() == hand
                && isCastingStaff(player.getUseItem()) && isCastingStaff(stack);
        if (using && (castingStack != player.getItemInHand(hand) || castingHand != hand || released >= 0)) {
            castingHand = hand;
            castingStack = player.getItemInHand(hand);
            started = now - Math.min(EXTEND_TICKS, player.getTicksUsingItem());
            released = -1;
        }
        if (castingStack.isEmpty() || castingHand != hand) return;
        if (castingStack != player.getItemInHand(hand) || !isCastingStaff(stack)) {
            castingStack = ItemStack.EMPTY;
            return;
        }
        float extended = ease((now - started) / EXTEND_TICKS);
        if (!using) {
            if (released < 0) {
                released = now;
                releaseAmount = extended;
            }
            extended = releaseAmount * (1F - ease((now - released) / RETRACT_TICKS));
            if (extended <= 0) {
                castingStack = ItemStack.EMPTY;
                return;
            }
        }

        boolean left = (hand == InteractionHand.MAIN_HAND ? player.getMainArm()
                : player.getMainArm().getOpposite()) == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        var context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        var pose = event.getPoseStack();
        event.setCanceled(true);
        pose.pushPose();
        try {
            pose.translate(side * (.56F - .28F * extended), -.52F + .14F * extended, -.72F - .38F * extended);
            pose.mulPose(Axis.XP.rotationDegrees(-42F * extended));
            pose.mulPose(Axis.ZP.rotationDegrees(9F * side * extended));
            if (!player.isInvisible() && mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
                pose.pushPose();
                try {
                    var grip = ModularStaffRenderer.firstPersonGrip(left);
                    pose.translate(grip.x, grip.y, grip.z);
                    pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, side * .21F, -.33F, 1F));
                    pose.translate(side * 5F / 16F, -10F / 16F, 0);
                    if (left) renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
                    else renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
                } finally {
                    pose.popPose();
                }
            }
            mc.getItemRenderer().renderStatic(player, stack, context, left, pose, event.getMultiBufferSource(),
                    player.level(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player.getId());
            if (using) ModularStaffRenderer.renderCastParticles(pose, left, event.getMultiBufferSource(), now - started);
        } finally {
            pose.popPose();
        }
    }

    private static float ease(float progress) {
        float t = Mth.clamp(progress, 0F, 1F);
        return t * t * (3F - 2F * t);
    }
}
