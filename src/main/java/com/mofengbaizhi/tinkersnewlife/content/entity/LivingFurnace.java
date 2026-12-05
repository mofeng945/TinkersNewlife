package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.melting.IMeltingContainer;
import slimeknights.tconstruct.library.recipe.melting.IMeltingRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class LivingFurnace extends PathfinderMob implements IMeltingContainer {
    private static final String ACTIVE = "tnl_living_furnace";
    private static final String STORED = "tnl_living_furnace_saved";
    private static final int[] HEALTH = {20,50,100,100,200};
    private static final int[] CAPACITY = {8000,18000,36000,40000,80000};
    private static final int[] TEMPERATURE = {1000,1000,1500,1750,2100};
    private static final EntityDataAccessor<CompoundTag> VIEW =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.COMPOUND_TAG);

    public final SimpleContainer input = new SimpleContainer(1);
    private final List<FluidStack> fluids = new ArrayList<>();
    private int rank = 1;
    private int progress;
    private int required;
    private IMeltingRecipe heatingRecipe;

    public LivingFurnace(EntityType<? extends LivingFurnace> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .28);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VIEW, new CompoundTag());
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE) || super.isInvulnerableTo(source);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public ItemStack getStack() { return input.getItem(0); }
    @Override public IOreRate getOreRate() { return (type, amount) -> amount; }

    private CompoundTag state() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Rank", rank);
        ListTag list = new ListTag();
        for (FluidStack fluid : fluids) list.add(fluid.writeToNBT(new CompoundTag()));
        tag.put("Fluids", list);
        return tag;
    }

    private void restore(CompoundTag tag) {
        rank = Math.max(1, Math.min(5, tag.getInt("Rank")));
        fluids.clear();
        for (var item : tag.getList("Fluids", 10)) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT((CompoundTag) item);
            if (!fluid.isEmpty()) fluids.add(fluid);
        }
        sync();
    }

    private void sync() { entityData.set(VIEW, state()); }

    public CompoundTag view() { return entityData.get(VIEW); }
    public static int capacity(CompoundTag view) { return CAPACITY[Math.max(1, Math.min(5, view.getInt("Rank"))) - 1]; }
    public static int temperature(CompoundTag view) { return TEMPERATURE[Math.max(1, Math.min(5, view.getInt("Rank"))) - 1]; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Furnace", state());
        tag.put("Input", getStack().save(new CompoundTag()));
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        restore(tag.getCompound("Furnace"));
        input.setItem(0, ItemStack.of(tag.getCompound("Input")));
    }

    private static CompoundTag ownerData(ServerPlayer owner) {
        CompoundTag data = owner.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    @SubscribeEvent
    public static void recoverFollow(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer owner)
                || owner.tickCount % 20 != 0 || !owner.isAlive()) return;
        var data = owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var active = data.getCompound(ACTIVE);
        ServerLevel world = owner.serverLevel();
        if (!active.hasUUID("Id") || !world.dimension().location().toString().equals(active.getString("Dimension"))) return;
        if (world.getEntity(active.getUUID("Id")) != null) return;
        ChunkPos chunk = new ChunkPos(BlockPos.of(active.getLong("Pos")));
        if (world.areEntitiesLoaded(chunk.toLong())) {
            if (world.getEntity(active.getUUID("Id")) == null) data.remove(ACTIVE);
        } else {
            world.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, chunk, 2, owner.getId());
        }
    }

    private void remember(ServerPlayer owner) {
        CompoundTag data = ownerData(owner);
        CompoundTag active = data.getCompound(ACTIVE);
        active.putUUID("Id", getUUID());
        active.putString("Dimension", level().dimension().location().toString());
        active.putLong("Pos", blockPosition().asLong());
        data.put(ACTIVE, active);
    }

    public static boolean toggle(ServerPlayer owner, int level) {
        CompoundTag data = ownerData(owner);
        CompoundTag active = data.getCompound(ACTIVE);
        if (active.hasUUID("Id")) {
            for (ServerLevel world : owner.server.getAllLevels()) {
                if (!world.dimension().location().toString().equals(active.getString("Dimension"))) continue;
                var entity = world.getEntity(active.getUUID("Id"));
                if (entity == null) {
                    ChunkPos lastChunk = new ChunkPos(BlockPos.of(active.getLong("Pos")));
                    if (!world.areEntitiesLoaded(lastChunk.toLong())) {
                        world.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, lastChunk, 2, owner.getId());
                        return false;
                    }
                    entity = world.getEntity(active.getUUID("Id"));
                }
                if (entity instanceof LivingFurnace furnace && furnace.isAlive()
                        && owner.getUUID().equals(furnace.ownerId())) {
                    data.put(STORED, furnace.state());
                    data.remove(ACTIVE);
                    ItemStack remaining = furnace.input.removeItemNoUpdate(0);
                    if (!remaining.isEmpty()) ItemHandlerHelper.giveItemToPlayer(owner, remaining);
                    furnace.discard();
                    return true;
                }
                if (entity != null && entity.isAlive()) return false;
                break;
            }
            data.remove(ACTIVE);
        }
        LivingFurnace furnace = ModEntities.LIVING_FURNACE.get().create(owner.serverLevel());
        if (furnace == null) return false;
        furnace.restore(data.getCompound(STORED));
        furnace.rank = Math.max(1, Math.min(5, level));
        furnace.getPersistentData().putUUID("Owner", owner.getUUID());
        Objects.requireNonNull(furnace.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(HEALTH[furnace.rank - 1]);
        furnace.setHealth(furnace.getMaxHealth());
        furnace.setPersistenceRequired();
        if (!furnace.placeNear(owner) || !owner.serverLevel().addFreshEntity(furnace)) return false;
        furnace.sync();
        furnace.remember(owner);
        data.remove(STORED);
        return true;
    }

    private java.util.UUID ownerId() {
        return getPersistentData().hasUUID("Owner") ? getPersistentData().getUUID("Owner") : null;
    }

    public boolean ownedBy(Player player) { return player.getUUID().equals(ownerId()); }

    private boolean placeNear(Player owner) {
        for (BlockPos pos : BlockPos.withinManhattan(owner.blockPosition(), 3, 2, 3)) {
            if (pos.equals(owner.blockPosition()) || !level().getWorldBorder().isWithinBounds(pos)
                    || !level().getBlockState(pos.below()).isFaceSturdy(level(), pos.below(), net.minecraft.core.Direction.UP)
                    || level().getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)
                    || !level().getFluidState(pos).isEmpty()
                    || !level().getFluidState(pos.above()).isEmpty()) continue;
            var bounds = getBoundingBox().move(pos.getX() + .5 - getX(), pos.getY() - getY(), pos.getZ() + .5 - getZ());
            if (bounds.intersects(owner.getBoundingBox()) || !level().noCollision(this, bounds)) continue;
            moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, getYRot(), 0);
            getNavigation().stop();
            return true;
        }
        return false;
    }

    @Override public void die(DamageSource source) {
        if (level() instanceof ServerLevel world && ownerId() != null) {
            ServerPlayer owner = world.getServer().getPlayerList().getPlayer(ownerId());
            if (owner != null) {
                CompoundTag data = ownerData(owner);
                CompoundTag active = data.getCompound(ACTIVE);
                if (active.hasUUID("Id") && getUUID().equals(active.getUUID("Id"))) data.remove(ACTIVE);
            }
            ItemStack remaining = input.removeItemNoUpdate(0);
            if (!remaining.isEmpty()) spawnAtLocation(remaining);
        }
        super.die(source);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        ServerPlayer owner = ownerId() == null ? null : world.getServer().getPlayerList().getPlayer(ownerId());
        if (owner != null && owner.level() == world) {
            if (tickCount % 10 == 0) {
                double distance = distanceToSqr(owner);
                if (distance > 256 && placeNear(owner)) getNavigation().stop();
                else if (distance > 64) getNavigation().moveTo(owner, 1);
                else getNavigation().stop();
                remember(owner);
            }
            if (tickCount % 10 == 0 && !fluids.isEmpty()) GroundFurnaceCast.pour(this, owner);
        }
        if (tickCount % 16 == 0) melt();
    }

    private void melt() {
        if (getStack().isEmpty()) { resetHeating(); heatingRecipe = null; return; }
        IMeltingRecipe recipe = level().getRecipeManager()
                .getRecipeFor(TinkerRecipeTypes.MELTING.get(), this, level()).orElse(null);
        if (recipe != heatingRecipe) { progress = 0; heatingRecipe = recipe; }
        if (recipe == null || recipe.getTemperature(this) > TEMPERATURE[rank - 1]) {
            resetHeating();
            return;
        }
        required = Math.max(1, recipe.getTime(this));
        if (progress < required && ++progress < required) return;
        FluidStack output = recipe.getOutput(this);
        int occupied = fluids.stream().mapToInt(FluidStack::getAmount).sum();
        if (output.isEmpty() || output.getAmount() > CAPACITY[rank - 1] - occupied) return;
        for (FluidStack fluid : fluids) {
            if (fluid.isFluidEqual(output)) {
                fluid.grow(output.getAmount());
                finishMelting();
                return;
            }
        }
        fluids.add(output.copy());
        finishMelting();
    }

    private void finishMelting() {
        input.removeItem(0, 1);
        progress = 0;
        sync();
    }

    public void resetHeating() { progress = required = 0; }

    public int heatPercent() { return required == 0 ? 0 : (int) (progress * 100L / required); }

    public FluidStack bottom() { return fluids.isEmpty() ? FluidStack.EMPTY : fluids.get(0).copy(); }

    void drainBottom(int amount) {
        if (amount <= 0 || fluids.isEmpty()) return;
        FluidStack bottom = fluids.get(0);
        bottom.shrink(amount);
        if (bottom.isEmpty()) fluids.remove(0);
        sync();
    }

    public void moveToBottom(int index) {
        if (index <= 0 || index >= fluids.size()) return;
        fluids.add(0, fluids.remove(index));
        sync();
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!ownedBy(player)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer owner) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && !fluids.isEmpty()) {
                IFluidHandlerItem tank = held.copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
                if (tank != null) {
                    int filled = tank.fill(bottom(), IFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0) {
                        drainBottom(filled);
                        if (held.getCount() == 1) player.setItemInHand(hand, tank.getContainer());
                        else { held.shrink(1); ItemHandlerHelper.giveItemToPlayer(player, tank.getContainer()); }
                        return InteractionResult.CONSUME;
                    }
                }
            }
            NetworkHooks.openScreen(owner, new SimpleMenuProvider(
                    (id, inv, p) -> new LivingFurnaceMenu(id, inv, this),
                    Component.translatable("entity.tinkersnewlife.living_furnace")), buf -> buf.writeVarInt(getId()));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
