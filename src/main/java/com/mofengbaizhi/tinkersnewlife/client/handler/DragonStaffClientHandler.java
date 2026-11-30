package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.DragonStaffAnimation;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.util.TruePierce;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class DragonStaffClientHandler {
    private DragonStaffClientHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (!event.isAttack() || player == null || !DragonStaffAnimation.holdingStaff(player)) return;
        HitResult hit = minecraft.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.BLOCK) return; // Leave block breaking alone.
        if (hit instanceof EntityHitResult entityHit
                && TruePierce.resolveVictim(entityHit.getEntity()) instanceof TamableAnimal dragon
                && dragon.isOwnedBy(player)) {
            var id = ForgeRegistries.ENTITY_TYPES.getKey(dragon.getType());
            // Owned-dragon commands have a separate server gate and authoritative animation.
            if (id != null && id.getNamespace().equals("iceandfire") && id.getPath().contains("dragon")
                    && !id.getPath().contains("multipart")) return;
        }
        if (player.getAttackStrengthScale(0) < 1 || player.isUsingItem()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        DragonStaffAnimation.beginAttack(player);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var level = Minecraft.getInstance().level;
        if (level != null) level.players().forEach(DragonStaffAnimation::observe);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderHeldStaff(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var stack = event.getItemStack();
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof DragonStaffItem)) return;
        var frame = DragonStaffAnimation.frame(player, event.getPartialTick());
        if (frame == null) return;

        // Replace the vanilla swing with a staff and skinned arm sharing the animated grip.
        event.setCanceled(true);
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        ItemDisplayContext context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            DragonStaffAnimation.firstPerson(pose, player, stack, context, event.getEquipProgress(), frame);
            if (!player.isInvisible() && minecraft.getEntityRenderDispatcher().getRenderer(player)
                    instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
                // Staff mesh grip: center of the wrapped section, in centered model coordinates.
                var grip = new org.joml.Vector3f(0, (6.7f - 8f) / 16f, 0);
                var display = new PoseStack();
                minecraft.getItemRenderer().getModel(stack, player.level(), player, 0)
                        .getTransforms().getTransform(context).apply(left, display);
                display.last().pose().transformPosition(grip);
                float side = left ? -1 : 1;
                pose.pushPose();
                try {
                    pose.translate(grip.x, grip.y, grip.z);
                    // Align the arm from its hand end toward the lower, near-camera shoulder.
                    pose.mulPose(new org.joml.Quaternionf().rotationTo(0, -1, 0, side * .24f, -.57f, .78f));
                    pose.translate(side * 5f / 16f, -10f / 16f, 0);
                    if (left) renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
                    else renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
                } finally {
                    pose.popPose();
                }
            }
            minecraft.getItemRenderer().renderStatic(player, stack, context, left, pose, event.getMultiBufferSource(),
                    player.level(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player.getId() + context.ordinal());
        } finally {
            pose.popPose();
        }
    }
}
