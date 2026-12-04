package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.anim.AnimationClip;
import com.mofengbaizhi.tinkersnewlife.client.renderer.SpearChargeAnimation;
import com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** First-person right-click pose. Vanilla still renders the hand and the tool. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class SpearFirstPersonHandler {
    private SpearFirstPersonHandler() {}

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
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) return;
        float time = SpearChargeAnimation.visualTime(player, event.getPartialTick());
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SpearItem)) return;
        if (time <= 0.0F) {
            if (player.getMainArm() != HumanoidArm.RIGHT || player.isUsingItem()) return;
            float progress = SpearChargeAnimation.jabProgress(player, event.getPartialTick());
            if (!(progress > 0 && progress < 1) && !player.swinging) return;
            // Replace the entire held-item pass: no vanilla attack transform can follow the jab.
            event.setCanceled(true);
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            try {
                SpearChargeAnimation.nativeFirstPersonJab(pose, progress, 0);
                pose.translate(.56f, -.52f, -.72);
                Minecraft.getInstance().getItemRenderer().renderStatic(player, stack,
                        ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false, pose, event.getMultiBufferSource(),
                        player.level(), event.getPackedLight(), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        player.getId() + ItemDisplayContext.FIRST_PERSON_RIGHT_HAND.ordinal());
            } finally {
                pose.popPose();
            }
            return;
        }
        if (player.getMainArm() == HumanoidArm.RIGHT) event.getPoseStack().translate(0, 0, -.20 * SpearChargeAnimation.visualWeight(time));

        HumanoidArm arm = player.getMainArm();
        AnimationClip clip = AnimationClip.spearFirstPerson();
        if (clip != null) {
            PoseStack delta = new PoseStack();
            SpearChargeAnimation.firstPersonStroke(delta, time);
            clip.applyItem(delta, time, arm, baseTransform(stack, player, arm, event.getEquipProgress()));
            Matrix4f blended = SpearChargeAnimation.blendTransform(new Matrix4f(), delta.last().pose(),
                    SpearChargeAnimation.visualWeight(time));
            SpearChargeAnimation.applyTransform(event.getPoseStack(), blended);
            return;
        }

        float charge = Mth.clamp(time / SpearChargeAnimation.RAISE_END, 0.0F, 1.0F);
        float attack = Mth.clamp((time - SpearChargeAnimation.RAISE_END)
                / (SpearChargeAnimation.ATTACK_END - SpearChargeAnimation.RAISE_END), 0.0F, 1.0F);
        // Vanilla applies the grip offset after the event; fallback must become identity at time zero.
        SpearChargeAnimation.firstPersonSimple(event.getPoseStack(), arm,
                SpearChargeAnimation.visualWeight(time) * charge, attack);
    }

    /** H · D: vanilla's hand offset times the model's first-person display transform. */
    private static Matrix4f baseTransform(ItemStack stack, LocalPlayer player, HumanoidArm arm, float equipProgress) {
        PoseStack tmp = new PoseStack();
        boolean left = arm == HumanoidArm.LEFT;
        tmp.translate(left ? -0.56F : 0.56F, -0.52F - 0.6F * equipProgress, -0.72D);
        try {
            var model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, 0);
            var context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            model.getTransforms().getTransform(context).apply(left, tmp);
        } catch (RuntimeException ignored) {
            // Unknown model transform: keep the vanilla hand offset.
        }
        Matrix4f matrix = tmp.last().pose();
        return Math.abs(matrix.determinant()) > 1.0E-6F ? matrix : null;
    }
}
