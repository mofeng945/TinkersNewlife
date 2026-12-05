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
        ItemStack shown = !cooling ? ItemStack.of(state.getCompound("Output")) : ItemStack.EMPTY;
        if (shown.isEmpty()) {
            shown = carrier.copy();
            shown.removeTagKey(GroundFurnaceCast.DISPLAY);
        }

        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        pose.pushPose();
        try {
            pose.translate(0, .036, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(.48F, .48F, .48F);
            Minecraft.getInstance().getItemRenderer().renderStatic(shown, ItemDisplayContext.NONE,
                    light, OverlayTexture.NO_OVERLAY, pose, buffers, stand.level(), stand.getId());
        } finally {
            pose.popPose();
        }
        if (!cooling) return;
        FluidStack fluid = FluidStack.loadFluidStackFromNBT(state.getCompound("Fluid"));
        if (fluid.isEmpty()) return;
        double elapsed = time - state.getLong("Started");
        double duration = Math.max(1, state.getLong("Ready") - state.getLong("Started"));
        float heat = (float) Mth.clamp(1 - elapsed / duration, 0, 1);
        var pool = FluidCuboid.builder().from(5, 1.22F, 5).to(11, 1.22F + .42F * heat, 11)
                .face(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST).build();
        pose.pushPose();
        try {
            pose.translate(-.5, 0, -.5);
            FluidRenderer.renderScaledCuboid(pose, buffers, pool, fluid, 0F, fluid.getAmount(), light, false);
        } finally {
            pose.popPose();
        }
    }
}
