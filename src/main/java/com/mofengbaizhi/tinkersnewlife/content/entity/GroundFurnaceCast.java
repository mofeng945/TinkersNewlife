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
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;

import java.util.Comparator;
import java.util.ArrayList;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class GroundFurnaceCast {
    public static final String DISPLAY = "tnl_ground_cast_display";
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
            updateDisplay(stand, tag);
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

    static boolean seek(LivingFurnace furnace, ServerPlayer owner) {
        Level world = furnace.level();
        FluidStack fluid = furnace.bottom();
        if (fluid.isEmpty()) return false;
        var casts = world.getEntitiesOfClass(ArmorStand.class, furnace.getBoundingBox().inflate(8), stand ->
                available(stand, owner) && stand.distanceToSqr(furnace) <= 64);
        casts.sort(Comparator.comparingDouble(furnace::distanceToSqr));
        var batch = new ArrayList<ArmorStand>();
        int availableFluid = fluid.getAmount();
        for (ArmorStand stand : casts) {
            Pour task = recipe(world, stand, fluid);
            if (task == null || task.amount() > availableFluid || !visible(furnace, stand)) continue;
            batch.add(stand);
            availableFluid -= task.amount();
        }
        if (!furnace.isSitting() && batch.size() >= 4) {
            furnace.beginBatch(batch, fluid);
            return true;
        }
        for (ArmorStand stand : casts) {
            Pour recipe = recipe(world, stand, fluid);
            if (recipe == null) continue;
            double distance = stand.distanceToSqr(furnace);
            if (distance > 5.29) {
                if (!furnace.isSitting() && furnace.getNavigation().moveTo(stand, 1)) return true;
                continue;
            }
            if (recipe.amount() > fluid.getAmount()) furnace.refusePour(owner);
            else furnace.beginPour(stand, fluid);
            return true;
        }
        return false;
    }

    static boolean finishPour(LivingFurnace furnace, ServerPlayer owner, ArmorStand stand, FluidStack expected, boolean batch) {
        if (stand == null || !available(stand, owner)
                || stand.distanceToSqr(furnace) > (batch ? 64 : 6.25)
                || batch && !visible(furnace, stand)) return false;
        FluidStack fluid = furnace.bottom();
        if (!fluid.isFluidEqual(expected)) return false;
        Pour recipe = recipe(furnace.level(), stand, fluid);
        if (recipe == null) return false;
        if (recipe.amount() > fluid.getAmount()) {
            if (!batch) furnace.refusePour(owner);
            return false;
        }
        CompoundTag tag = stand.getPersistentData().getCompound(CAST);
        tag.put("Output", recipe.output().save(new CompoundTag()));
        tag.putBoolean("Consumed", recipe.consumed());
        tag.putLong("Ready", furnace.level().getGameTime() + recipe.cooling());
        tag.putLong("Started", furnace.level().getGameTime());
        tag.put("Fluid", fluid.copy().writeToNBT(new CompoundTag()));
        updateDisplay(stand, tag);
        furnace.drainBottom(recipe.amount());
        return true;
    }

    @SubscribeEvent
    public static void updateLegacyDisplay(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof ArmorStand stand && !stand.level().isClientSide
                && stand.getPersistentData().contains(CAST)) {
            ItemStack held = stand.getMainHandItem();
            if (!held.hasTag() || !held.getTag().contains(DISPLAY)
                    || !held.getTag().getCompound(DISPLAY).contains("Consumed")) {
                updateDisplay(stand, stand.getPersistentData().getCompound(CAST));
            }
        }
    }

    private static void updateDisplay(ArmorStand stand, CompoundTag data) {
        ItemStack carrier = ItemStack.of(data.getCompound("Cast"));
        if (carrier.isEmpty()) return;
        CompoundTag display = new CompoundTag();
        for (String key : new String[] {"Output", "Started", "Ready", "Fluid"}) {
            if (data.contains(key)) display.put(key, data.get(key).copy());
        }
        display.putBoolean("Consumed", data.getBoolean("Consumed"));
        carrier.getOrCreateTag().put(DISPLAY, display);
        stand.setItemSlot(EquipmentSlot.MAINHAND, carrier);
    }

    private static boolean visible(LivingFurnace furnace, ArmorStand stand) {
        return furnace.level().clip(new net.minecraft.world.level.ClipContext(
                furnace.position().add(0, furnace.isSitting() ? .28 : .47, 0),
                stand.position().add(0, .24, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, furnace)).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private static boolean available(ArmorStand stand, Player owner) {
        CompoundTag tag = stand.getPersistentData().getCompound(CAST);
        return stand.isAlive() && owned(tag, owner) && !tag.contains("Output");
    }

    private static Pour recipe(Level world, ArmorStand stand, FluidStack fluid) {
        ItemStack cast = ItemStack.of(stand.getPersistentData().getCompound(CAST).getCompound("Cast"));
        boolean basin = cast.is(TinkerTags.Items.BASIN_EMPTY_CASTS);
        boolean emptyCast = basin || cast.is(TinkerTags.Items.TABLE_EMPTY_CASTS);
        ICastingContainer input = new CastInput(emptyCast ? ItemStack.EMPTY : cast, fluid);
        var type = basin ? TinkerRecipeTypes.CASTING_BASIN.get() : TinkerRecipeTypes.CASTING_TABLE.get();
        var recipe = world.getRecipeManager().getRecipeFor(type, input, world).orElse(null);
        if (recipe == null || recipe.getId().equals(
                com.mofengbaizhi.tinkersnewlife.TinkersNewlife.prefix("casting/artifice_slime"))) return null;
        int amount = recipe.getFluidAmount(input);
        ItemStack output = recipe.assemble(input, world.registryAccess());
        return amount <= 0 || output.isEmpty() ? null : new Pour(amount, output, !emptyCast && recipe.isConsumed(input),
                Math.max(0, recipe.getCoolingTime(input)));
    }

    private record Pour(int amount, ItemStack output, boolean consumed, int cooling) {}

    private record CastInput(ItemStack cast, FluidStack fluid) implements ICastingContainer {
        @Override public ItemStack getStack() { return cast; }
        @Override public Fluid getFluid() { return fluid.getFluid(); }
        @Override public CompoundTag getFluidTag() { return fluid.getTag(); }
    }
}
