package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class ClayTauntIndicator {
    private static final ResourceLocation ICON = new ResourceLocation(TinkersNewlife.MOD_ID,
            "textures/entity/effect/clay_taunt_anger.png");
    private static final String START = "tnl_clay_taunt_start";
    private static final int DURATION = 24;

    private ClayTauntIndicator() {}

    public static void show(int targetId) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var target = level.getEntity(targetId);
        if (target != null) target.getPersistentData().putInt(START, target.tickCount);
    }

    @SubscribeEvent
    public static void render(RenderLivingEvent.Post<?, ?> event) {
        var target = event.getEntity();
        var data = target.getPersistentData();
        if (!data.contains(START)) return;
        float age = target.tickCount - data.getInt(START) + event.getPartialTick();
        if (age >= DURATION || !target.isAlive()) {
            data.remove(START);
            return;
        }
        if (target.isInvisible()) return;

        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0, target.getBbHeight() + .38, 0);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        float shake = (float) Math.sin(age * 2.4F);
        pose.translate(shake * .045F, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(shake * 10));
        var consumer = event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(ICON));
        var matrix = pose.last().pose();
        var normal = pose.last().normal();
        int alpha = (int) (255 * Math.min(1, (DURATION - age) / 5));
        float half = .22F;
        consumer.vertex(matrix, -half, -half, 0).color(255, 255, 255, alpha).uv(0, 1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
        consumer.vertex(matrix, half, -half, 0).color(255, 255, 255, alpha).uv(1, 1)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
        consumer.vertex(matrix, half, half, 0).color(255, 255, 255, alpha).uv(1, 0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
        consumer.vertex(matrix, -half, half, 0).color(255, 255, 255, alpha).uv(0, 0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
        pose.popPose();
    }
}
