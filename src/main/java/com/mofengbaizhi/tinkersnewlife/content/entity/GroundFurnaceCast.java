package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;

import java.util.Comparator;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class GroundFurnaceCast {
    private static final String CAST = "tnl_ground_cast";

    private GroundFurnaceCast() {}

    @SubscribeEvent
    public static void place(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (!player.isShiftKeyDown() || !held.is(TinkerTags.Items.CASTS)) return;
        Level world = event.getLevel();
        BlockPos pos = event.getPos().relative(event.getFace());
        if (!player.mayUseItemAt(pos, event.getFace(), held)
                || !world.getWorldBorder().isWithinBounds(pos)
                || !world.getBlockState(pos).isAir() || !world.getFluidState(pos).isEmpty()
                || !world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), net.minecraft.core.Direction.UP)) return;
        if (world instanceof ServerLevel) {
            ArmorStand stand = new ArmorStand(world, pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            stand.setInvisible(true);
            stand.setShowArms(true);
            stand.setRightArmPose(new Rotations(0, 0, 0));
            stand.setNoGravity(true);
            stand.setInvulnerable(true);
            if (!world.noCollision(stand, stand.getBoundingBox())
                    || !world.getEntitiesOfClass(ArmorStand.class, stand.getBoundingBox(),
                        marker -> marker.getPersistentData().contains(CAST)).isEmpty()) return;
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Owner", player.getUUID());
            tag.put("Cast", held.copyWithCount(1).save(new CompoundTag()));
            stand.getPersistentData().put(CAST, tag);
            stand.setItemSlot(EquipmentSlot.MAINHAND, held.copyWithCount(1));
            if (!world.addFreshEntity(stand)) return;
            held.shrink(1);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(world.isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void guard(AttackEntityEvent event) {
        if (event.getTarget() instanceof ArmorStand stand && stand.getPersistentData().contains(CAST)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void collect(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget() instanceof ArmorStand stand && collect(stand, event.getEntity())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void collect(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof ArmorStand stand && collect(stand, event.getEntity())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean collect(ArmorStand stand, Player player) {
        if (!stand.getPersistentData().contains(CAST)) return false;
        CompoundTag data = stand.getPersistentData().getCompound(CAST);
        if (!owned(data, player) || stand.level().getGameTime() < data.getLong("Ready")) return true;
        ItemStack cast = ItemStack.of(data.getCompound("Cast"));
        ItemStack output = ItemStack.of(data.getCompound("Output"));
        stand.discard();
        if (!data.getBoolean("Consumed") && !cast.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, cast);
        if (!output.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, output);
        return true;
    }

    private static boolean owned(CompoundTag tag, Player player) {
        return tag.hasUUID("Owner") && player.getUUID().equals(tag.getUUID("Owner"));
    }

    static void pour(LivingFurnace furnace, Player owner) {
        Level world = furnace.level();
        FluidStack fluid = furnace.bottom();
        var casts = world.getEntitiesOfClass(ArmorStand.class, furnace.getBoundingBox().inflate(8), stand -> {
            CompoundTag tag = stand.getPersistentData().getCompound(CAST);
            return owned(tag, owner) && !tag.contains("Output") && stand.distanceToSqr(furnace) <= 64;
        });
        casts.sort(Comparator.comparingDouble(furnace::distanceToSqr));
        for (ArmorStand stand : casts) {
            CompoundTag tag = stand.getPersistentData().getCompound(CAST);
            ItemStack cast = ItemStack.of(tag.getCompound("Cast"));
            boolean basin = cast.is(TinkerTags.Items.BASIN_EMPTY_CASTS);
            boolean emptyCast = basin || cast.is(TinkerTags.Items.TABLE_EMPTY_CASTS);
            ICastingContainer input = new CastInput(emptyCast ? ItemStack.EMPTY : cast, fluid);
            var recipeType = basin ? TinkerRecipeTypes.CASTING_BASIN.get() : TinkerRecipeTypes.CASTING_TABLE.get();
            var recipe = world.getRecipeManager().getRecipeFor(recipeType, input, world).orElse(null);
            if (recipe == null) continue;
            int required = recipe.getFluidAmount(input);
            if (required <= 0) continue;
            if (required > fluid.getAmount()) {
                furnace.refusePour(owner);
                return;
            }
            var output = recipe.assemble(input, world.registryAccess());
            if (output.isEmpty()) continue;
            tag.put("Output", output.save(new CompoundTag()));
            boolean consumed = !emptyCast && recipe.isConsumed(input);
            tag.putBoolean("Consumed", consumed);
            tag.putLong("Ready", world.getGameTime() + Math.max(0, recipe.getCoolingTime(input)));
            if (consumed) stand.setItemSlot(EquipmentSlot.MAINHAND, output.copy());
            furnace.drainBottom(required);
            return;
        }
    }

    private record CastInput(ItemStack cast, FluidStack fluid) implements ICastingContainer {
        @Override public ItemStack getStack() { return cast; }
        @Override public Fluid getFluid() { return fluid.getFluid(); }
        @Override public CompoundTag getFluidTag() { return fluid.getTag(); }
    }
}
