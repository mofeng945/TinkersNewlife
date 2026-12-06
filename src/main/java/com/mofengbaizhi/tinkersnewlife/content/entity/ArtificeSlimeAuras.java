package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class ArtificeSlimeAuras {
    private static final UUID GRAVITY_ID = UUID.fromString("34fb8bf9-0658-4baa-9f39-bef75a14d528");
    private static final AttributeModifier GRAVITY = new AttributeModifier(GRAVITY_ID, "Artifice slime gravity",
            -.5, AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final String GRAVITY_UNTIL = "tnl_artifice_gravity_until";

    private static final Map<ServerLevel, ArtificeSlimeAuraCycle> BLOCK_AURAS = new WeakHashMap<>();

    private ArtificeSlimeAuras() {}

    static void tick(ArtificeSlime slime, ServerLevel level) {
        boolean crops = slime.hasAura(ArtificeSlimeCrystal.EARTH);
        boolean lava = slime.hasAura(ArtificeSlimeCrystal.ICHOR);
        if (slime.hasAura(ArtificeSlimeCrystal.SKY)) {
            for (var target : level.getEntitiesOfClass(LivingEntity.class, area(slime), LivingEntity::isAlive)) {
                var gravity = target.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
                if (gravity == null) continue;
                if (gravity.getModifier(GRAVITY_ID) == null) gravity.addTransientModifier(GRAVITY);
                target.getPersistentData().putLong(GRAVITY_UNTIL, level.getGameTime() + 21);
            }
        }
        if (!crops && !lava) return;

        var cycle = BLOCK_AURAS.computeIfAbsent(level, ignored -> new ArtificeSlimeAuraCycle());
        cycle.begin(level.getGameTime());
        var center = slime.blockPosition();
        int randomTicks = level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        double growthTicks = randomTicks * (20.0 / 4096);
        var random = level.getRandom();
        for (var pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
            if (!level.hasChunkAt(pos)) continue;
            if (crops && growthTicks > 0 && level.getBlockState(pos).is(BlockTags.CROPS)
                    && cycle.claimCrop(pos.asLong())) {
                int ticks = (int) growthTicks;
                if (random.nextDouble() < growthTicks - ticks) ticks++;
                for (int i = 0; i < ticks; i++) {
                    var state = level.getBlockState(pos);
                    if (!state.is(BlockTags.CROPS) || !state.isRandomlyTicking()) break;
                    state.randomTick(level, pos, random);
                }
            }
            if (lava && level.getBlockEntity(pos) instanceof HeatingStructureBlockEntity furnace
                    && cycle.claimFurnace(pos.asLong())) fuel(level, furnace);
        }
    }

    private static void fuel(ServerLevel level, HeatingStructureBlockEntity furnace) {
        var structure = furnace.getStructure();
        if (structure == null) return;
        int left = 50;
        for (var pos : structure.getTanks()) {
            if (!level.hasChunkAt(pos)) continue;
            var tank = level.getBlockEntity(pos);
            if (tank == null) continue;
            var fluid = tank.getCapability(ForgeCapabilities.FLUID_HANDLER).resolve().orElse(null);
            if (fluid == null) continue;
            left -= fluid.fill(new FluidStack(Fluids.LAVA, left), IFluidHandler.FluidAction.EXECUTE);
            if (left == 0) break;
        }
    }

    private static AABB area(LivingEntity entity) {
        return new AABB(entity.blockPosition().offset(-2, -2, -2), entity.blockPosition().offset(3, 3, 3));
    }

    @SubscribeEvent
    public static void expireGravity(LivingEvent.LivingTickEvent event) {
        var target = event.getEntity();
        var data = target.getPersistentData();
        if (target.level().isClientSide || !data.contains(GRAVITY_UNTIL)
                || target.level().getGameTime() < data.getLong(GRAVITY_UNTIL)) return;
        var gravity = target.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (gravity != null) gravity.removeModifier(GRAVITY_ID);
        data.remove(GRAVITY_UNTIL);
    }

    @SubscribeEvent
    public static void dodgeProjectile(LivingAttackEvent event) {
        var target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level) || !event.getSource().is(DamageTypeTags.IS_PROJECTILE)) return;
        boolean protectedBySlime = !level.getEntitiesOfClass(ArtificeSlime.class, area(target).inflate(1),
                slime -> slime.isAlive() && slime.hasAura(ArtificeSlimeCrystal.ENDER)
                        && area(slime).intersects(target.getBoundingBox())).isEmpty();
        if (!protectedBySlime) return;

        var random = target.getRandom();
        for (int attempt = 0; attempt < 16; attempt++) {
            double x = target.getX() + (random.nextDouble() - .5) * 16;
            double y = target.getY() + random.nextInt(16) - 8;
            double z = target.getZ() + (random.nextDouble() - .5) * 16;
            if (!level.hasChunkAt(BlockPos.containing(x, y, z))) continue;
            var teleport = net.minecraftforge.event.ForgeEventFactory.onEnderTeleport(target, x, y, z);
            if (teleport.isCanceled()) continue;
            var origin = target.position();
            if (target.randomTeleport(teleport.getTargetX(), teleport.getTargetY(), teleport.getTargetZ(), true)) {
                level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.ENDERMAN_TELEPORT,
                        target.getSoundSource(), 1, 1);
                target.playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 1);
                event.setCanceled(true);
                return;
            }
        }
    }
}
