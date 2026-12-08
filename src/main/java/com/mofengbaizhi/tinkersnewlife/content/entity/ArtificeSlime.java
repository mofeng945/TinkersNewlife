package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;

public final class ArtificeSlime extends Slime {
    private static final int MAX_SOURCE_SEARCH = 256;
    private static final Direction[] NEIGHBORS = Direction.values();
    public static final int DIGEST_TICKS = 20_000;
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PINK = SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> DIGESTION = SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> SHAKE = SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.INT);
    private final int[] crystals = {-1, -1, -1, -1};
    private final int[] remaining = new int[4];
    // Model-local coordinates measured from the center, in thousandths of a block at stage one.
    private final int[] crystalAnchors = {-83, 85, -250, 83, 85, -250, -83, -25, -250, 83, -25, -250};
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.INT);
    public static final int SWALLOW_WINDUP = 8;
    public static final int SWALLOW_DIVE = 20;
    private static final EntityDataAccessor<Integer> SWALLOW_AGE =
            SynchedEntityData.defineId(ArtificeSlime.class, EntityDataSerializers.INT);
    private Slime swallowTarget;
    private double swallowApex;
    private int swallowRetry;
    private int soakedTicks;
    private boolean variantRolled;

    public ArtificeSlime(EntityType<? extends ArtificeSlime> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 1;
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(goal -> true);
    }

    @Override protected ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.ARTIFICE_SLIME.get()));
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    @Override protected boolean isDealsDamage() { return false; }

    // The vanilla size stays at one. Growth and the fixed four-way split use our stage.
    @Override public void setSize(int size, boolean resetHealth) {}

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STAGE, 1);
        entityData.define(GROWTH, 0);
        entityData.define(PINK, false);
        entityData.define(DIGESTION, new CompoundTag());
        entityData.define(SHAKE, 0);
        entityData.define(SWALLOW_AGE, -1);
    }

    public int swallowAge() { return entityData.get(SWALLOW_AGE); }

    public int growth() { return entityData.get(GROWTH); }
    public int stage() { return entityData.get(STAGE); }
    public boolean isPink() { return entityData.get(PINK); }
    public int shakeTicks() { return entityData.get(SHAKE); }
    public CompoundTag digestion() { return entityData.get(DIGESTION); }

    private void applyStage(int stage, boolean heal) {
        entityData.set(STAGE, stage);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(stage * stage);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.2F + .1F * stage);
        xpReward = stage;
        setHealth(heal ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
    }

    @Override protected float getSoundVolume() { return .4F * stage(); }

    @Override public EntityDimensions getDimensions(Pose pose) {
        return EntityType.SLIME.getDimensions().scale(.255F * stage());
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STAGE.equals(key)) refreshDimensions();
    }

    @Override public boolean canBeLeashed(Player player) { return !isLeashed(); }

    @Override protected void tickLeash() {
        super.tickLeash();
        var holder = getLeashHolder();
        if (holder == null || holder.level() != level()) return;

        Vec3 offset = holder.position().subtract(position());
        double distance = offset.length();
        if (distance > 10) {
            dropLeash(true, true);
        } else if (distance > 2.5) {
            Vec3 direction = offset.scale(1 / distance);
            double pull = Mth.clamp((distance - 2.5) * .10, 0, .4);
            setDeltaMovement(getDeltaMovement().add(direction.scale(pull)));
        }
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || !isAlive()) return;
        if (!variantRolled) {
            variantRolled = true;
            entityData.set(PINK, random.nextInt(100) == 0);
        }
        if (shakeTicks() > 0) entityData.set(SHAKE, shakeTicks() - 1);
        tickGrowth(server);
        boolean finished = false;
        boolean digesting = false;
        for (int slot = 0; slot < remaining.length; slot++) {
            if (remaining[slot] > 0 && --remaining[slot] == 0) {
                crystals[slot] = -1;
                finished = true;
            }
            digesting |= remaining[slot] > 0;
        }
        if (finished || digesting && tickCount % 20 == 0) syncDigestion();
        if (server.getGameTime() % 20 == 0) ArtificeSlimeAuras.tick(this, server);
        if (swallowTarget != null) {
            tickSwallow();
            return;
        }
        if (getTarget() instanceof Slime prey && canSwallow(prey) && onGround() && !isLeashed()
                && !isNoAi() && tickCount >= swallowRetry && distanceToSqr(prey) <= 9) {
            swallowTarget = prey;
            swallowApex = Math.max(getY() + 1.5, prey.getBoundingBox().maxY + .7);
            entityData.set(SWALLOW_AGE, 0);
            getNavigation().stop();
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (tickCount % 20 == 0) {
            Slime prey = stage() >= 3 && !isLeashed() ? server.getEntitiesOfClass(Slime.class, getBoundingBox().inflate(8), this::canSwallow)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null) : null;
            if (prey != getTarget()) setTarget(prey);
        }
    }

    private void tickGrowth(ServerLevel server) {
        if (stage() >= 4) return;
        var pos = blockPosition();
        var state = server.getBlockState(pos);
        var fluid = state.getFluidState();
        var kind = ArtificeSlimeCrystal.fromFluid(fluid);
        if (kind == null || !(state.getBlock() instanceof LiquidBlock)
                || getY() >= pos.getY() + fluid.getHeight(server, pos)) {
            soakedTicks = 0;
            return;
        }
        if (++soakedTicks < 20) return;
        soakedTicks = 0;
        int nextGrowth = Math.min(100, growth() + kind.growth());
        entityData.set(GROWTH, nextGrowth);
        if (nextGrowth < 100) return;
        var source = findSlimeSource(server, pos, kind);
        if (source != null && server.setBlockAndUpdate(source, Blocks.AIR.defaultBlockState())) {
            entityData.set(GROWTH, 0);
            applyStage(stage() + 1, true);
        }
    }

    private static BlockPos findSlimeSource(ServerLevel level, BlockPos origin, ArtificeSlimeCrystal kind) {
        var pending = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        pending.add(origin);
        visited.add(origin);
        for (int checked = 0; checked < MAX_SOURCE_SEARCH && !pending.isEmpty(); checked++) {
            var pos = pending.removeFirst();
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            var fluid = state.getFluidState();
            if (!(state.getBlock() instanceof LiquidBlock) || ArtificeSlimeCrystal.fromFluid(fluid) != kind) continue;
            if (fluid.isSource()) return pos;
            for (var direction : NEIGHBORS) {
                var neighbor = pos.relative(direction);
                if (visited.add(neighbor)) pending.addLast(neighbor);
            }
        }
        return null;
    }

    private boolean canSwallow(Slime slime) {
        return !(slime instanceof ArtificeSlime) && slime.isAlive() && slime.getSize() < stage();
    }

    @Override public void travel(Vec3 input) {
        if (swallowTarget != null && !level().isClientSide) return;
        super.travel(input);
    }

    private void tickSwallow() {
        Slime prey = swallowTarget;
        int age = swallowAge() + 1;
        if (!canSwallow(prey) || prey.level() != level() || isLeashed() || isNoAi()
                || distanceToSqr(prey) > 36 || age > SWALLOW_DIVE + 18) {
            finishSwallow();
            return;
        }
        entityData.set(SWALLOW_AGE, age);
        fallDistance = 0;
        getLookControl().setLookAt(prey, 40, 30);
        if (age <= SWALLOW_WINDUP) return;

        Vec3 horizontal = new Vec3(prey.getX() - getX(), 0, prey.getZ() - getZ());
        boolean diving = age >= SWALLOW_DIVE;
        double limit = diving ? .28 : .47;
        if (horizontal.lengthSqr() > limit * limit) horizontal = horizontal.normalize().scale(limit);
        double vertical = diving ? -.57 : Mth.clamp(swallowApex - getY(), -.15, .46);
        move(net.minecraft.world.entity.MoverType.SELF, horizontal.add(0, vertical, 0));
        setDeltaMovement(Vec3.ZERO);

        if (diving) {
            if (getBoundingBox().inflate(.03, .10, .03).intersects(prey.getBoundingBox())) {
                prey.discard();
                playSound(SoundEvents.SLIME_SQUISH, .7F, 1);
                finishSwallow();
            } else if (onGround()) {
                finishSwallow();
            }
        } else if (vertical > .15 && verticalCollision) {
            finishSwallow();
        }
    }

    private void finishSwallow() {
        swallowTarget = null;
        entityData.set(SWALLOW_AGE, -1);
        swallowRetry = tickCount + 20;
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
    }

    @Override public void remove(RemovalReason reason) {
        if (reason == RemovalReason.KILLED && !isRemoved() && level() instanceof ServerLevel server && stage() > 1) {
            for (int i = 0; i < 4; i++) {
                var child = getType().create(server);
                if (!(child instanceof ArtificeSlime slime)) continue;
                slime.applyStage(stage() - 1, true);
                slime.setCustomName(getCustomName());
                slime.setNoAi(isNoAi());
                slime.setInvulnerable(isInvulnerable());
                double offset = stage() / 4.0;
                slime.moveTo(getX() + ((i & 1) == 0 ? -offset : offset), getY() + .25,
                        getZ() + (i < 2 ? -offset : offset), random.nextFloat() * 360, 0);
                server.addFreshEntity(slime);
            }
        }
        super.remove(reason);
    }

    public boolean hasAura(ArtificeSlimeCrystal crystal) {
        for (int i = 0; i < crystals.length; i++) {
            if (crystals[i] == crystal.ordinal() && remaining[i] > DIGEST_TICKS / 2) return true;
        }
        return false;
    }

    private void syncDigestion() {
        var state = new CompoundTag();
        state.putIntArray("Crystals", crystals);
        state.putIntArray("Remaining", remaining);
        state.putIntArray("Anchors", crystalAnchors);
        state.putLong("Tick", level().getGameTime());
        entityData.set(DIGESTION, state);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ArtificeStage", stage());
        tag.putInt("ArtificeGrowth", growth());
        tag.putInt("ArtificeSoaked", soakedTicks);
        tag.putBoolean("ArtificePink", isPink());
        tag.putBoolean("ArtificeVariantRolled", variantRolled);
        tag.putIntArray("ArtificeCrystals", crystals);
        tag.putIntArray("ArtificeRemaining", remaining);
        tag.putIntArray("ArtificeCrystalAnchors", crystalAnchors);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        applyStage(Mth.clamp(tag.getInt("ArtificeStage"), 1, 4), false);
        entityData.set(GROWTH, Mth.clamp(tag.getInt("ArtificeGrowth"), 0, 100));
        soakedTicks = Mth.clamp(tag.getInt("ArtificeSoaked"), 0, 19);
        variantRolled = tag.getBoolean("ArtificeVariantRolled");
        entityData.set(PINK, tag.getBoolean("ArtificePink"));
        var savedCrystals = tag.getIntArray("ArtificeCrystals");
        var savedTime = tag.getIntArray("ArtificeRemaining");
        var savedAnchors = tag.getIntArray("ArtificeCrystalAnchors");
        if (savedAnchors.length == crystalAnchors.length) {
            for (int i = 0; i < savedAnchors.length; i++) crystalAnchors[i] = Mth.clamp(savedAnchors[i], -250, 250);
        }
        Arrays.fill(crystals, -1);
        Arrays.fill(remaining, 0);
        for (int i = 0; i < Math.min(crystals.length, Math.min(savedCrystals.length, savedTime.length)); i++) {
            if (savedCrystals[i] < 0 || savedCrystals[i] >= ArtificeSlimeCrystal.values().length) continue;
            if (savedTime[i] <= 0) continue;
            crystals[i] = savedCrystals[i];
            remaining[i] = Math.min(DIGEST_TICKS, savedTime[i]);
        }
        syncDigestion();
    }

    @Override public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var crystal = ArtificeSlimeCrystal.fromItem(stack);
        if (isAlive() && stage() > 1 && crystal != null) return feed(player, stack, crystal, hit);
        return super.interactAt(player, hit, hand);
    }

    private void anchorCrystal(int slot, Vec3 hit) {
        Vec3 local = hit.yRot(yBodyRot * Mth.DEG_TO_RAD);
        double scale = stage();
        double x = local.x / scale;
        double y = .25 - local.y / scale;
        double z = -local.z / scale;
        double extent = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
        if (extent < .001) return;
        crystalAnchors[slot * 3] = (int) Math.round(250 * x / extent);
        crystalAnchors[slot * 3 + 1] = (int) Math.round(250 * y / extent);
        crystalAnchors[slot * 3 + 2] = (int) Math.round(250 * z / extent);
    }

    private InteractionResult feed(Player player, ItemStack stack, ArtificeSlimeCrystal crystal, Vec3 hit) {
        if (!level().isClientSide) {
            int capacity = stage() == 4 ? 4 : stage() - 1;
            for (int i = 0; i < capacity; i++) {
                if (remaining[i] != 0) continue;
                crystals[i] = crystal.ordinal();
                remaining[i] = DIGEST_TICKS;
                anchorCrystal(i, hit);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                syncDigestion();
                playSound(SoundEvents.SLIME_SQUISH, .65F, 1.1F);
                return InteractionResult.CONSUME;
            }
            entityData.set(SHAKE, 14);
            playSound(SoundEvents.SLIME_HURT, .45F, .85F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.LEAD)) return super.mobInteract(player, hand);
        if (stage() > 1) {
            var crystal = ArtificeSlimeCrystal.fromItem(held);
            if (crystal == null) return InteractionResult.PASS;
            var eye = player.getEyePosition();
            var hit = getBoundingBox().clip(eye, eye.add(player.getLookAngle().scale(player.getEntityReach())))
                    .orElse(eye);
            return feed(player, held, crystal, hit.subtract(position()));
        }
        if (!level().isClientSide) {
            if (!player.getInventory().add(new ItemStack(ModItems.ARTIFICE_SLIME.get()))) return InteractionResult.PASS;
            playSound(SoundEvents.ITEM_PICKUP, .45F, 1.2F);
            if (isLeashed()) dropLeash(true, true);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
