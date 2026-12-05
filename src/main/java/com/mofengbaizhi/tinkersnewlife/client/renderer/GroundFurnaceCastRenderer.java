package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.GroundFurnaceCast;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import slimeknights.mantle.client.render.FluidCuboid;
import slimeknights.mantle.client.render.FluidRenderer;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT)
public final class GroundFurnaceCastRenderer {
    private static final float ITEM_SCALE = .48F;
    private GroundFurnaceCastRenderer() {}

    @SubscribeEvent
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof ArmorStand stand)) return;
        ItemStack carrier = stand.getMainHandItem();
        CompoundTag tag = carrier.getTag();
        if (tag == null || !tag.contains(GroundFurnaceCast.DISPLAY)) return;
        event.setCanceled(true);
        CompoundTag state = tag.getCompound(GroundFurnaceCast.DISPLAY);
        double time = stand.level().getGameTime() + event.getPartialTick();
        boolean cooling = time < state.getLong("Ready");
        ItemStack cast = carrier.copy();
        cast.removeTagKey(GroundFurnaceCast.DISPLAY);
        ItemStack output = ItemStack.of(state.getCompound("Output"));
        if (cooling || !state.getBoolean("Consumed") || output.isEmpty()) {
            drawItem(event, stand, cast, .036);
        }
        if (!cooling) {
            if (!output.isEmpty()) drawItem(event, stand, output, .074);
            return;
        }
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        FluidStack fluid = FluidStack.loadFluidStackFromNBT(state.getCompound("Fluid"));
        if (fluid.isEmpty()) return;
        double elapsed = time - state.getLong("Started");
        double duration = Math.max(1, state.getLong("Ready") - state.getLong("Started"));
        float heat = (float) Mth.clamp(1 - elapsed / duration, 0, 1);
        float reveal = Mth.clamp(1F - heat * 2F, 0F, 1F);
        if (reveal > 0 && !output.isEmpty()) drawItem(event, stand, output, .036 + .038 * reveal);
        float radius = 1.9F * (1F - reveal * .7F);
        var pool = FluidCuboid.builder().from(8 - radius, .83F, 8 - radius).to(8 + radius, .83F + .15F * heat, 8 + radius)
                .face(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST).build();
        pose.pushPose();
        try {
            pose.translate(-.5, 0, -.5);
            FluidRenderer.renderScaledCuboid(pose, buffers, pool, fluid, 0F, fluid.getAmount(), light, false);
        } finally {
            pose.popPose();
        }
    }
    private static void drawItem(RenderLivingEvent.Pre<?, ?> event, ArmorStand stand, ItemStack stack,
                                 double height) {
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(0, height, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE,
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY, pose, event.getMultiBufferSource(),
                    stand.level(), stand.getId());
        } finally {
            pose.popPose();
        }
    }
}
