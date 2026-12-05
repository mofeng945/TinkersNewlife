package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.menu.PortableTankMenu;
import com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.entitymelting.EntityMeltingRecipeCache;
import slimeknights.tconstruct.library.recipe.melting.IMeltingContainer;

import java.util.*;

final class MeltingHellDomain {
    private static final ThreadLocal<LivingEntity> NO_KNOCKBACK = new ThreadLocal<>();
    private static final Map<ServerLevel, List<MeltingHellDomain>> ACTIVE = new WeakHashMap<>();
    private static final Map<ServerLevel, Set<LivingEntity>> SLOWED = new WeakHashMap<>();
    private static final AttributeModifier SLOW = new AttributeModifier(
            UUID.fromString("09b9db54-a54e-4b5a-aa75-66af6edf63db"), "melting hell", -0.99,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final double AIM = Math.cos(Math.toRadians(5));
    private static final ResourceLocation SOUL = new ResourceLocation("tconstruct", "liquid_soul");

    private final UUID owner;
    private final MeltingHellSpell spell;
    private final AABB bounds;
    private final BlockPos center;
    private final int size;
    private final long start;
    private final long end;
    private final float damage;
    private final int conversion;
    private final List<FluidStack> fluids = new ArrayList<>();

    private MeltingHellDomain(MeltingHellSpell spell, ServerPlayer player, BlockPos center,
                              int size, int duration, float damage, int conversion) {
        this.owner = player.getUUID();
        this.spell = spell;
        this.center = center;
        this.size = size;
        this.damage = damage;
        this.conversion = conversion;
        start = player.level().getGameTime();
        end = start + duration;
        int radius = size / 2;
        bounds = new AABB(center.offset(-radius, -radius, -radius), center.offset(radius + 1, radius + 1, radius + 1));
    }

    static Target target(ServerPlayer player, double range) {
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double best = block.getType() == HitResult.Type.MISS ? range : eye.distanceTo(block.getLocation());
        Target result = block.getType() == HitResult.Type.MISS ? null : new Target(block.getBlockPos(), null);
        for (var candidate : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(range * 0.09 + 2),
                entity -> entity != player && entity.isAlive() && !entity.isSpectator() && entity.isPickable())) {
            AABB box = candidate.getBoundingBox();
            Vec3 point = box.clip(eye, end).orElse(box.getCenter());
            Vec3 offset = point.subtract(eye);
            double distance = offset.length();
            if (distance >= best || distance == 0 || look.dot(offset) < AIM * distance) continue;
            if (level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            best = distance;
            result = new Target(BlockPos.containing(point), candidate.getUUID());
        }
        return result;
    }

    record Target(BlockPos position, UUID entityId) implements io.redspace.ironsspellbooks.api.spells.ICastData {
        BlockPos resolve(ServerLevel level) {
            if (entityId != null && level.getEntity(entityId) instanceof LivingEntity entity && entity.isAlive()) {
                return BlockPos.containing(entity.getBoundingBox().getCenter());
            }
            return position;
        }

        @Override public void reset() {}
    }

    static void suppressKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() == NO_KNOCKBACK.get()) event.setCanceled(true);
    }

    static void start(MeltingHellSpell spell, ServerPlayer player, BlockPos center, int size,
                      int duration, float damage, int conversion) {
        var level = player.serverLevel();
        var domain = new MeltingHellDomain(spell, player, center, size, duration, damage, conversion);
        ACTIVE.computeIfAbsent(level, ignored -> new ArrayList<>()).add(domain);
        domain.sendVisual(level);
    }

    static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var domains = ACTIVE.get(level);
        if (domains == null) return;
        long now = level.getGameTime();
        Set<LivingEntity> slow = new HashSet<>();
        for (var iterator = domains.iterator(); iterator.hasNext();) {
            var domain = iterator.next();
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(domain.owner);
            if (now >= domain.end || player == null || !player.isAlive() || player.serverLevel() != level) {
                if (player != null) domain.deposit(player);
                if (now < domain.end) domain.sendVisual(level, now);
                iterator.remove();
                continue;
            }
            if (now > domain.start && (now - domain.start) % 20 == 0) domain.sendVisual(level);
            domain.process(level, player, slow, (now - domain.start) % 10 == 0);
        }
        Set<LivingEntity> previous = SLOWED.getOrDefault(level, Set.of());
        for (var entity : previous) if (!slow.contains(entity)) slow(entity, false);
        for (var entity : slow) {
            slow(entity, true);
            if (entity.isFallFlying() || entity instanceof ServerPlayer player && player.getAbilities().flying) {
                var movement = entity.getDeltaMovement();
                entity.setDeltaMovement(movement.scale(0.01));
                entity.hurtMarked = true;
            }
        }
        if (domains.isEmpty()) {
            ACTIVE.remove(level);
            SLOWED.remove(level);
        } else {
            SLOWED.put(level, slow);
        }
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ACTIVE.forEach((level, domains) -> {
            domains.removeIf(domain -> {
                if (!domain.owner.equals(player.getUUID())) return false;
                domain.deposit(player);
                domain.sendVisual(level, level.getGameTime());
                return true;
            });
        });
    }

    private void process(ServerLevel level, ServerPlayer player, Set<LivingEntity> slowed, boolean pulse) {
        if ((level.getGameTime() - start) % 4 == 0) {
            for (int i = 0; i < size * 2; i++) {
                double x = bounds.minX + level.random.nextDouble() * size;
                double y = bounds.minY + level.random.nextDouble() * size;
                double z = bounds.minZ + level.random.nextDouble() * size;
                level.sendParticles(ParticleTypes.FLAME, x, y, z, 2, 0.12, 0.28, 0.12, 0.015);
            }
        }
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
            slowed.add(target);
            if (!pulse || damage <= 0) continue;
            var recipe = EntityMeltingRecipeCache.findRecipe(level.getRecipeManager(), target.getType());
            var soul = ForgeRegistries.FLUIDS.getValue(SOUL);
            FluidStack output = recipe != null ? recipe.getOutput(target)
                    : soul == null ? FluidStack.EMPTY : new FluidStack(soul, 1);
            float health = target.getHealth();
            if (hurt(target, player) && !output.isEmpty()) {
                collect(output, Math.round((double) output.getAmount() * conversion * Math.max(0, health - target.getHealth())));
            }
        }
        if (!pulse) return;
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, bounds)) {
            ItemStack stack = drop.getItem();
            var input = new MeltingInput(stack);
            level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MELTING.get(), input, level).ifPresent(recipe -> {
                FluidStack output = recipe.getOutput(input);
                if (output.isEmpty()) return;
                collect(output, (long) output.getAmount() * stack.getCount());
                drop.discard();
            });
        }
    }

    private boolean hurt(LivingEntity target, ServerPlayer player) {
        LivingEntity previous = NO_KNOCKBACK.get();
        NO_KNOCKBACK.set(target);
        try {
            return target.hurt(spell.getDamageSource(player, player), damage);
        } finally {
            if (previous == null) NO_KNOCKBACK.remove();
            else NO_KNOCKBACK.set(previous);
        }
    }

    private void collect(FluidStack output, long amount) {
        if (amount <= 0) return;
        for (var fluid : fluids) {
            if (fluid.isFluidEqual(output)) {
                fluid.setAmount((int) Math.min(Integer.MAX_VALUE, fluid.getAmount() + amount));
                return;
            }
        }
        FluidStack newFluid = output.copy();
        newFluid.setAmount((int) Math.min(Integer.MAX_VALUE, amount));
        fluids.add(newFluid);
    }

    private void deposit(ServerPlayer player) {
        if (!fluids.isEmpty() && SpellRegistry.getSpell(PortableTankSpell.ID) instanceof PortableTankSpell tank) {
            PortableTankMenu.deposit(player, tank.capacity(player), fluids);
        }
    }

    private void sendVisual(ServerLevel level) {
        sendVisual(level, end);
    }

    private void sendVisual(ServerLevel level, long visualEnd) {
        TinkersNewlife.CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(center.getX(), center.getY(), center.getZ(), 64, level.dimension())),
                new PacketMeltingHell(owner, center, size, start, visualEnd));
    }

    private static void slow(LivingEntity entity, boolean apply) {
        for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, ForgeMod.SWIM_SPEED.get())) {
            var instance = entity.getAttribute(attribute);
            if (instance == null) continue;
            if (apply) {
                if (!instance.hasModifier(SLOW)) instance.addTransientModifier(SLOW);
            } else {
                instance.removeModifier(SLOW.getId());
            }
        }
    }

    private record MeltingInput(ItemStack stack) implements IMeltingContainer {
        @Override public ItemStack getStack() { return stack; }
        @Override public IOreRate getOreRate() { return (type, amount) -> amount; }
    }
}
