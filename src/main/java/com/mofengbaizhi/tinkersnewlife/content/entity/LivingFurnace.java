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
import net.minecraft.world.entity.decoration.ArmorStand;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;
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
public final class LivingFurnace extends PathfinderMob implements IMeltingContainer, GeoEntity {
    private static final String ACTIVE = "tnl_living_furnace";
    private static final String STORED = "tnl_living_furnace_saved";
    private static final int[] HEALTH = {20,50,100,100,200};
    private static final int[] CAPACITY = {8000,18000,36000,40000,80000};
    private static final int[] TEMPERATURE = {1000,1000,1500,1750,2100};
    public static final int TRANSITION_TICKS = 24;
    public static final int POUR_TICKS = 26;
    public static final int BATCH_OPEN = 9;
    public static final int BATCH_SPIN = 38;
    private static final int BATCH_TICKS = 56;
    private static final RawAnimation BLINK = RawAnimation.begin().thenPlay("animation.living_furnace.blink");
    private static final RawAnimation BREATHE = RawAnimation.begin().thenLoop("animation.living_furnace.breathe");
    private static final RawAnimation DOZE = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.doze");
    private static final RawAnimation CURIOUS = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.curious_spin");
    private static final RawAnimation BATCH = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.batch_pour");
    private static final EntityDataAccessor<Byte> IDLE_ACTION =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.BYTE);
    private record BatchCast(java.util.UUID target, int release) {}
    private java.util.List<BatchCast> batchTargets = java.util.List.of();
    private long nextIdle;
    private long idleEnd;
    private static final int POUR_RELEASE = 10;
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.living_furnace.walk");
    private static final RawAnimation SIT = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.sit");
    private static final RawAnimation POUR = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.pour");
    private static final RawAnimation REFUSE = RawAnimation.begin().thenPlayAndHold("animation.living_furnace.refuse");
    private static final EntityDataAccessor<CompoundTag> POUR_VIEW =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.COMPOUND_TAG);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private java.util.UUID pourTarget;
    private static final EntityDataAccessor<Long> ARRIVAL =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DEPARTURE =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> REFUSAL =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> SITTING =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> VIEW =
            SynchedEntityData.defineId(LivingFurnace.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int[] BASE_INPUT_SLOTS = {8, 16, 32, 64, 81};
    public static final int MAX_INPUT_SLOTS = 81;
    private static final int LEGACY_MAX_INPUT_SLOTS = 256;
    private com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceControllerView alloyController;
    public SimpleContainer input = createInput(BASE_INPUT_SLOTS[0]);
    private final List<ItemStack> overflowInput = new ArrayList<>();

    private static SimpleContainer createInput(int slots) {
        return new SimpleContainer(slots) {
            @Override public int getMaxStackSize() { return 1; }
        };
    }

    public static int inputSlots(CompoundTag view) {
        int saved = view.getInt("InputSlots");
        int rank = Math.max(1, Math.min(5, view.getInt("Rank")));
        return saved > 0 ? Math.min(MAX_INPUT_SLOTS, saved) : BASE_INPUT_SLOTS[rank - 1];
    }

    private int meltingSlot;
    private boolean followingOwner;
    private final List<FluidStack> fluids = new ArrayList<>();
    private int rank = 1;
    private int storageCapacity = CAPACITY[0];
    private double meltingSpeed = 1D;
    private final double[] progress = new double[MAX_INPUT_SLOTS];
    private boolean melting;
    private final int[] required = new int[MAX_INPUT_SLOTS];
    private final int[] requiredTemperature = new int[MAX_INPUT_SLOTS];
    private final IMeltingRecipe[] heatingRecipe = new IMeltingRecipe[MAX_INPUT_SLOTS];
    private final ItemStack[] heatingInput = new ItemStack[MAX_INPUT_SLOTS];

    public LivingFurnace(EntityType<? extends LivingFurnace> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .28);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VIEW, new CompoundTag());
        entityData.define(POUR_VIEW, new CompoundTag());
        entityData.define(IDLE_ACTION, (byte) 0);
        entityData.define(ARRIVAL, -1L);
        entityData.define(DEPARTURE, -1L);
        entityData.define(REFUSAL, -1L);
        entityData.define(SITTING, false);
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE) || super.isInvulnerableTo(source);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public ItemStack getStack() { return input.getItem(meltingSlot); }
    @Override public IOreRate getOreRate() { return (type, amount) -> amount; }

    private CompoundTag state() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Rank", rank);
        tag.putInt("Capacity", storageCapacity);
        tag.putDouble("MeltingSpeed", meltingSpeed);
        tag.putInt("InputSlots", input.getContainerSize());
        ListTag list = new ListTag();
        for (FluidStack fluid : fluids) list.add(fluid.writeToNBT(new CompoundTag()));
        tag.put("Fluids", list);
        return tag;
    }

    private void restore(CompoundTag tag) {
        rank = Math.max(1, Math.min(5, tag.getInt("Rank")));
        storageCapacity = capacity(tag);
        meltingSpeed = tag.contains("MeltingSpeed", 99) ? positiveMeltingSpeed(tag.getDouble("MeltingSpeed")) : 1D;
        input = createInput(inputSlots(tag));
        alloyController = null;
        fluids.clear();
        for (var item : tag.getList("Fluids", 10)) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT((CompoundTag) item);
            if (!fluid.isEmpty()) fluids.add(fluid);
        }
        sync();
    }

    private void sync() { entityData.set(VIEW, state()); }

    public CompoundTag view() { return entityData.get(VIEW); }
    public static int capacity(CompoundTag view) {
        int saved = view.getInt("Capacity");
        return saved > 0 ? saved : CAPACITY[Math.max(1, Math.min(5, view.getInt("Rank"))) - 1];
    }
    public static int temperature(CompoundTag view) { return TEMPERATURE[Math.max(1, Math.min(5, view.getInt("Rank"))) - 1]; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Furnace", state());
        var slots = net.minecraft.core.NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.getContainerSize(); slot++) slots.set(slot, input.getItem(slot));
        net.minecraft.world.ContainerHelper.saveAllItems(tag, slots);
        ListTag overflow = new ListTag();
        for (ItemStack stack : overflowInput) overflow.add(stack.save(new CompoundTag()));
        tag.put("InputOverflow", overflow);
        tag.putBoolean("Sitting", isSitting());
        if (isDeparting()) tag.putLong("Departure", departure());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        restore(tag.getCompound("Furnace"));
        overflowInput.clear();
        for (var raw : tag.getList("InputOverflow", 10)) {
            ItemStack stack = ItemStack.of((CompoundTag) raw);
            if (!stack.isEmpty()) overflowInput.add(stack);
        }
        if (tag.contains("Items")) {
            var slots = net.minecraft.core.NonNullList.withSize(tag.getCompound("Furnace").contains("InputSlots")
                    ? Math.max(1, Math.min(LEGACY_MAX_INPUT_SLOTS, tag.getCompound("Furnace").getInt("InputSlots")))
                    : 21, ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(tag, slots);
            int nextSlot = 0;
            for (ItemStack stack : slots) nextSlot = migrateInput(stack, nextSlot);
        } else {
            migrateInput(ItemStack.of(tag.getCompound("Input")), 0);
        }
        entityData.set(SITTING, tag.getBoolean("Sitting"));
        if (tag.contains("Departure")) entityData.set(DEPARTURE, tag.getLong("Departure"));
    }

    private int migrateInput(ItemStack stack, int slot) {
        while (!stack.isEmpty() && slot < input.getContainerSize()) {
            input.setItem(slot++, stack.split(1));
        }
        if (!stack.isEmpty()) overflowInput.add(stack);
        return slot;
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

    public enum ToggleResult { FAILED, SUMMONED, RECALLED }

    public static boolean hasActiveSummon(ServerPlayer owner) {
        return ownerData(owner).getCompound(ACTIVE).hasUUID("Id");
    }

    public static ToggleResult toggle(ServerPlayer owner, int level, double spellPower, BlockPos target) {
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
                        return ToggleResult.FAILED;
                    }
                    entity = world.getEntity(active.getUUID("Id"));
                }
                if (entity instanceof LivingFurnace furnace && furnace.isAlive() && !furnace.isDeparting()
                        && owner.getUUID().equals(furnace.ownerId())) {
                    data.put(STORED, furnace.state());
                    data.remove(ACTIVE);
                    for (ItemStack remaining : furnace.overflowInput) ItemHandlerHelper.giveItemToPlayer(owner, remaining);
                    furnace.overflowInput.clear();
                    for (ItemStack remaining : furnace.input.removeAllItems()) ItemHandlerHelper.giveItemToPlayer(owner, remaining);
                    furnace.entityData.set(DEPARTURE, world.getGameTime());
                    furnace.getNavigation().stop();
                    furnace.entityData.set(POUR_VIEW, new CompoundTag());
                    furnace.setInvulnerable(true);
                    return ToggleResult.RECALLED;
                }
                if (entity != null && entity.isAlive()) return ToggleResult.FAILED;
                break;
            }
            data.remove(ACTIVE);
        }
        ServerLevel world = owner.serverLevel();
        if (target == null || !world.hasChunkAt(target) || !world.isInWorldBounds(target.above())) return ToggleResult.FAILED;
        var surface = world.getBlockState(target).getCollisionShape(world, target);
        if (surface.isEmpty()) return ToggleResult.FAILED;
        LivingFurnace furnace = ModEntities.LIVING_FURNACE.get().create(world);
        if (furnace == null) return ToggleResult.FAILED;
        furnace.restore(data.getCompound(STORED));
        furnace.rank = Math.max(1, Math.min(5, level));
        var stats = summonStats(level, spellPower);
        furnace.meltingSpeed = stats.meltingSpeed();
        furnace.input = createInput(stats.slots());
        furnace.storageCapacity = stats.capacity();
        furnace.getPersistentData().putUUID("Owner", owner.getUUID());
        Objects.requireNonNull(furnace.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(HEALTH[furnace.rank - 1]);
        furnace.setHealth(furnace.getMaxHealth());
        furnace.setPersistenceRequired();
        furnace.entityData.set(ARRIVAL, owner.serverLevel().getGameTime());
        furnace.moveTo(target.getX() + .5, target.getY() + surface.max(net.minecraft.core.Direction.Axis.Y),
                target.getZ() + .5, owner.getYRot(), 0);
        var bounds = furnace.getBoundingBox();
        if (!world.getWorldBorder().isWithinBounds(bounds) || !world.noCollision(furnace, bounds)
                || !world.isUnobstructed(furnace) || !world.addFreshEntity(furnace)) return ToggleResult.FAILED;
        furnace.sync();
        furnace.remember(owner);
        data.remove(STORED);
        return ToggleResult.SUMMONED;
    }

    public long arrival() { return entityData.get(ARRIVAL); }
    public long departure() { return entityData.get(DEPARTURE); }
    public long refusal() { return entityData.get(REFUSAL); }
    public boolean isSitting() { return entityData.get(SITTING); }
    public boolean isDeparting() { return departure() >= 0; }

    public CompoundTag pourView() { return entityData.get(POUR_VIEW); }
    public long pourStart() { return pourView().contains("Start") ? pourView().getLong("Start") : -1L; }
    public boolean isPouring() { return pourStart() >= 0; }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animationCache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "furnace", 3, state -> {
            long now = level().getGameTime();
            if (refusal() >= 0 && now - refusal() < 16) return state.setAndContinue(REFUSE);
            if (isPouring()) return state.setAndContinue(pourView().getBoolean("Batch") ? BATCH : POUR);
            if (isSitting()) return state.setAndContinue(SIT);
            if (state.isMoving() && !isDeparting()) return state.setAndContinue(WALK);
            if (isDeparting() || arrival() >= 0 && now - arrival() < TRANSITION_TICKS) return PlayState.STOP;
            return state.setAndContinue(switch (entityData.get(IDLE_ACTION)) {
                case 1 -> DOZE;
                case 2 -> CURIOUS;
                default -> BREATHE;
            });
        }));
        controllers.add(new AnimationController<>(this, "blink", 0, state -> {
            long now = level().getGameTime();
            long phase = Math.floorMod(now + getId() * 19L, 97L);
            if (phase < 4 && entityData.get(IDLE_ACTION) != 1 && !isDeparting()
                    && (arrival() < 0 || now - arrival() >= TRANSITION_TICKS)) {
                return state.setAndContinue(BLINK);
            }
            state.getController().forceAnimationReset();
            return PlayState.STOP;
        }));
    }

    void beginPour(ArmorStand target, FluidStack fluid) {
        getNavigation().stop();
        entityData.set(IDLE_ACTION, (byte) 0);
        face(target);
        pourTarget = target.getUUID();
        CompoundTag data = new CompoundTag();
        data.putLong("Start", level().getGameTime());
        data.putLong("Target", target.blockPosition().asLong());
        data.put("Fluid", fluid.writeToNBT(new CompoundTag()));
        entityData.set(POUR_VIEW, data);
    }

    void beginBatch(java.util.List<ArmorStand> casts, FluidStack fluid) {
        getNavigation().stop();
        entityData.set(IDLE_ACTION, (byte) 0);
        face(casts.get(0));
        double startYaw = angleTo(casts.get(0));
        batchTargets = casts.stream().map(cast -> {
            double sweep = (angleTo(cast) - startYaw + 360) % 360;
            return new BatchCast(cast.getUUID(), BATCH_OPEN + (int) Math.round(sweep * BATCH_SPIN / 360));
        }).toList();
        CompoundTag data = new CompoundTag();
        data.putBoolean("Batch", true);
        data.putFloat("Yaw", (float) startYaw);
        data.putLong("Start", level().getGameTime());
        data.put("Fluid", fluid.writeToNBT(new CompoundTag()));
        entityData.set(POUR_VIEW, data);
    }

    private double angleTo(Entity target) {
        return Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
    }

    private void tickBatch(ServerLevel world, ServerPlayer owner, long age) {
        CompoundTag data = pourView().copy();
        FluidStack expected = FluidStack.loadFluidStackFromNBT(data.getCompound("Fluid"));
        ListTag streams = data.getList("Streams", 10);
        boolean changed = streams.removeIf(tag -> age - ((CompoundTag) tag).getLong("Age") >= 5);
        for (BatchCast task : batchTargets) {
            if (task.release() != age || !(world.getEntity(task.target()) instanceof ArmorStand cast)) continue;
            if (!GroundFurnaceCast.finishPour(this, owner, cast, expected, true)) continue;
            CompoundTag stream = new CompoundTag();
            stream.putLong("Target", cast.blockPosition().asLong());
            stream.putLong("Age", age);
            streams.add(stream);
            changed = true;
        }
        if (changed) {
            data.put("Streams", streams);
            entityData.set(POUR_VIEW, data);
        }
    }

    private void tickIdle(long now) {
        boolean available = !isSitting() && !isPouring() && getNavigation().isDone()
                && onGround() && getDeltaMovement().horizontalDistanceSqr() < .0025
                && (refusal() < 0 || now - refusal() >= 16);
        if (!available || now >= idleEnd) entityData.set(IDLE_ACTION, (byte) 0);
        if (nextIdle == 0 || !available && now >= nextIdle) nextIdle = now + 160 + random.nextInt(140);
        if (available && now >= nextIdle) {
            byte action = (byte) (1 + random.nextInt(2));
            entityData.set(IDLE_ACTION, action);
            idleEnd = now + (action == 1 ? 68 : 34);
            nextIdle = idleEnd + 160 + random.nextInt(140);
        }
    }

    private void face(Entity target) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        if (dx * dx + dz * dz <= 1.0E-4) return;
        float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void refusePour(ServerPlayer owner) {
        long now = level().getGameTime();
        if (refusal() >= 0 && now - refusal() < 60) return;
        getNavigation().stop();
        face(owner);
        entityData.set(REFUSAL, now);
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
                if (active.hasUUID("Id") && getUUID().equals(active.getUUID("Id"))) {
                    data.remove(ACTIVE);
                    if (com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isIronSpells()) {
                        com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.LivingFurnaceSpell.startCooldown(owner);
                    }
                }
            }
            for (ItemStack remaining : overflowInput) spawnAtLocation(remaining);
            overflowInput.clear();
            for (ItemStack remaining : input.removeAllItems()) spawnAtLocation(remaining);
        }
        super.die(source);
    }

    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (!isSitting() && !isDeparting()) playSound(net.minecraft.sounds.SoundEvents.STONE_STEP, .45F, .85F);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        long now = world.getGameTime();
        if (isDeparting()) {
            if (now - departure() >= TRANSITION_TICKS) discard();
            return;
        }
        if (arrival() >= 0 && now - arrival() < TRANSITION_TICKS) return;
        ServerPlayer owner = ownerId() == null ? null : world.getServer().getPlayerList().getPlayer(ownerId());
        if (isPouring()) {
            long age = now - pourStart();
            boolean batch = pourView().getBoolean("Batch");
            if (batch && owner != null && owner.level() == world) tickBatch(world, owner, age);
            if (!batch && age == POUR_RELEASE && owner != null && owner.level() == world) {
                ArmorStand stand = pourTarget != null && world.getEntity(pourTarget) instanceof ArmorStand cast ? cast : null;
                CompoundTag data = pourView().copy();
                if (GroundFurnaceCast.finishPour(this, owner, stand, FluidStack.loadFluidStackFromNBT(data.getCompound("Fluid")), false)) {
                    data.putBoolean("Released", true);
                    entityData.set(POUR_VIEW, data);
                }
            }
            if (age >= (batch ? BATCH_TICKS : POUR_TICKS)) {
                entityData.set(POUR_VIEW, new CompoundTag());
                pourTarget = null;
                batchTargets = java.util.List.of();
            }
            return;
        }
        if (owner != null && owner.level() == world && tickCount % 10 == 0) {
            double distance = distanceToSqr(owner);
            if (isSitting() || distance <= 1.75 * 1.75) followingOwner = false;
            else if (distance > 64) followingOwner = true;
            boolean refusing = refusal() >= 0 && now - refusal() < 16;
            if (refusing) getNavigation().stop();
            else if (!isSitting() && distance > 256 && placeNear(owner)) {
                followingOwner = false;
                getNavigation().stop();
            }
            else if (!GroundFurnaceCast.seek(this, owner)) {
                if (followingOwner) getNavigation().moveTo(owner, 1);
                else getNavigation().stop();
            }
            remember(owner);
        }
        if (owner != null && owner.level() == world && !overflowInput.isEmpty()) {
            for (ItemStack remaining : overflowInput) ItemHandlerHelper.giveItemToPlayer(owner, remaining);
            overflowInput.clear();
        }
        tickIdle(now);
        if (tickCount % 4 == 0) {
            melting = false;
            for (meltingSlot = 0; meltingSlot < input.getContainerSize(); meltingSlot++) melt(meltingSlot);
            meltingSlot = 0;
            if (melting) {
                var front = net.minecraft.world.phys.Vec3.directionFromRotation(0, yBodyRot);
                var mouth = position().add(front.scale(.49)).add(0, isSitting() ? .28 : .47, 0);
                world.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                        mouth.x, mouth.y, mouth.z, 3, .09, .05, .09, .012);
                if (tickCount % 20 == 0) playSound(net.minecraft.sounds.SoundEvents.FURNACE_FIRE_CRACKLE, .7F, 1F);
            }
            if (!fluids.isEmpty()) {
                if (alloyController == null || alloyController.getLevel() != world) {
                    alloyController = new com.mofengbaizhi.tinkersnewlife.content.menu.LivingFurnaceControllerView(
                            world, this, input.getContainerSize());
                }
                alloyController.alloy();
            }
        }
    }

    public record SummonStats(int capacity, int slots, double meltingSpeed) {}

    public static SummonStats summonStats(int level, double power) {
        int index = Math.max(1, Math.min(5, level)) - 1;
        double multiplier = positiveMeltingSpeed(power);
        int slots = (int) Math.max(1L, Math.min(MAX_INPUT_SLOTS, Math.round(BASE_INPUT_SLOTS[index] * multiplier)));
        int capacity = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, Math.round(CAPACITY[index] * multiplier)));
        return new SummonStats(capacity, slots, multiplier);
    }

    private static double positiveMeltingSpeed(double power) {
        return Double.isFinite(power) ? Math.max(0D, power) : 1D;
    }

    private void melt(int slot) {
        ItemStack current = getStack();
        if (heatingInput[slot] == null || !ItemStack.isSameItemSameTags(current, heatingInput[slot])) {
            resetHeating(slot);
            heatingInput[slot] = current.copyWithCount(1);
        }
        if (getStack().isEmpty()) { resetHeating(slot); heatingRecipe[slot] = null; return; }
        IMeltingRecipe recipe = level().getRecipeManager()
                .getRecipeFor(TinkerRecipeTypes.MELTING.get(), this, level()).orElse(null);
        if (recipe != heatingRecipe[slot]) { progress[slot] = 0; heatingRecipe[slot] = recipe; }
        if (recipe == null) {
            resetHeating(slot);
            return;
        }
        required[slot] = Math.max(1, recipe.getTime(this));
        requiredTemperature[slot] = recipe.getTemperature(this);
        if (requiredTemperature[slot] > TEMPERATURE[rank - 1]) {
            progress[slot] = 0;
            return;
        }
        double previous = progress[slot];
        progress[slot] = Math.min(required[slot], progress[slot] + meltingSpeed / 4D);
        melting |= progress[slot] > previous;
        if (progress[slot] < required[slot]) return;
        FluidStack output = recipe.getOutput(this);
        int occupied = fluids.stream().mapToInt(FluidStack::getAmount).sum();
        if (output.isEmpty() || output.getAmount() > storageCapacity - occupied) return;
        for (FluidStack fluid : fluids) {
            if (fluid.isFluidEqual(output)) {
                fluid.grow(output.getAmount());
                finishMelting(slot);
                return;
            }
        }
        fluids.add(output.copy());
        finishMelting(slot);
    }

    private void finishMelting(int slot) {
        input.removeItem(slot, 1);
        progress[slot] = 0;
        sync();
    }

    private void resetHeating(int slot) { progress[slot] = required[slot] = requiredTemperature[slot] = 0; }

    public int meltingProgress(int slot) { return (int) progress[slot]; }
    public int meltingRequired(int slot) { return required[slot]; }
    public int meltingTemperature(int slot) { return requiredTemperature[slot]; }

    public FluidStack bottom() { return fluids.isEmpty() ? FluidStack.EMPTY : fluids.get(0).copy(); }

    void drainBottom(int amount) {
        if (amount <= 0 || fluids.isEmpty()) return;
        FluidStack bottom = fluids.get(0);
        bottom.shrink(amount);
        if (bottom.isEmpty()) fluids.remove(0);
        sync();
    }

    public void replaceFluids(List<FluidStack> layers) {
        fluids.clear();
        for (FluidStack layer : layers) {
            if (!layer.isEmpty()) fluids.add(layer.copy());
        }
        sync();
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isDeparting()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!ownedBy(player)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer owner) {
            if (owner.isShiftKeyDown()) {
                entityData.set(SITTING, !isSitting());
                getNavigation().stop();
                owner.displayClientMessage(Component.translatable(isSitting()
                        ? "entity.tinkersnewlife.living_furnace.sitting"
                        : "entity.tinkersnewlife.living_furnace.following"), true);
                return InteractionResult.CONSUME;
            }
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && !fluids.isEmpty()) {
                IFluidHandlerItem tank = held.copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
                if (tank != null) {
                    var drained = bottom();
                    int filled = tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0) {
                        drainBottom(filled);
                        drained.setAmount(filled);
                        level().playSound(null, blockPosition(), slimeknights.mantle.fluid.FluidTransferHelper.getFillSound(drained),
                                net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
                        if (held.getCount() == 1) player.setItemInHand(hand, tank.getContainer());
                        else { held.shrink(1); ItemHandlerHelper.giveItemToPlayer(player, tank.getContainer()); }
                        return InteractionResult.CONSUME;
                    }
                }
            }
            NetworkHooks.openScreen(owner, new SimpleMenuProvider(
                    (id, inv, p) -> new LivingFurnaceMenu(id, inv, this),
                    Component.translatable("entity.tinkersnewlife.living_furnace")), buf -> { buf.writeVarInt(getId()); buf.writeVarInt(input.getContainerSize()); });
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
