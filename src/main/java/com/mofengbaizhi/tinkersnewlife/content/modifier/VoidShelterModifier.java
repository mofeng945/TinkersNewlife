package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.mofengbaizhi.tinkersnewlife.util.TruePierce;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierId;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = "tinkersnewlife")
public final class VoidShelterModifier extends Modifier {
    private static final ModifierId ID = new ModifierId(new ResourceLocation("tinkersnewlife", "void_shelter"));
    private static final MaterialId ETHERIUM = new MaterialId("tinkersnewlife", "etherium");
    private static final int PASSIVE_LEVEL = 6;
    private static final int DEFENSE_LEVEL = 3;
    private static final UUID GRAVITY_ID = UUID.fromString("26ea0919-0402-4947-93cf-48a751bf8671");
    private static final String REFLECTOR = "tinkersnewlife:void_shelter_reflector";
    private static final String REFLECT_TIME = "tinkersnewlife:void_shelter_reflect_time";
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    private static final int RECHECK_TICKS = 20;
    // Server-thread only. Keep eligibility separate from the current low-health presentation state.
    private static final Set<LivingEntity> DIRTY = new HashSet<>();
    private static final Set<LivingEntity> EQUIPPED = new HashSet<>();
    private static final Set<LivingEntity> ACTIVE = new HashSet<>();

    public interface ReflectedHomingProjectile {
        void tnl$voidShelterRetarget(Entity target, Vec3 velocity);
    }

    private static boolean wornArmor(ItemStack stack, EquipmentSlot slot) {
        return slot.getType() == EquipmentSlot.Type.ARMOR && stack.is(TinkerTags.Items.WORN_ARMOR)
                && LivingEntity.getEquipmentSlotForItem(stack) == slot;
    }

    private static boolean eligibleStack(ItemStack stack, EquipmentSlot slot) {
        return slot.getType() == EquipmentSlot.Type.HAND ? stack.is(TinkerTags.Items.SHIELDS) : wornArmor(stack, slot);
    }

    /** Gameplay and client render queries deliberately read live equipment, not the tick index. */
    public static int total(LivingEntity wearer) {
        if (!wearer.isAlive() || wearer.isSpectator()) return 0;
        int levels = 0;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (eligibleStack(stack, slot)) {
                levels += ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(stack), ID);
            }
        }
        return levels;
    }

    public static boolean hidesArmor(LivingEntity wearer, EquipmentSlot slot) {
        ItemStack stack = wearer.getItemBySlot(slot);
        if (!wornArmor(stack, slot)) return false;
        var tool = ToolHelper.getToolStack(stack);
        if (tool == null) return false;
        for (var material : tool.getMaterials()) {
            if (ETHERIUM.equals(material.getVariant().getId())) return total(wearer) >= PASSIVE_LEVEL;
        }
        return false;
    }

    /** Consulted only for motion at the bottom of the current dimension. */
    public static boolean hasFloor(LivingEntity wearer) {
        return total(wearer) >= PASSIVE_LEVEL;
    }

    private static boolean lowHealth(LivingEntity wearer) {
        return wearer.getHealth() <= 0.4F * wearer.getMaxHealth();
    }

    private static boolean defended(LivingEntity wearer) {
        return lowHealth(wearer) && total(wearer) >= DEFENSE_LEVEL;
    }

    /** Explicit pre-budget hook for attacks that bypass the Forge hurt pipeline by writing health. */
    public static float reduceDirect(LivingEntity target, Entity attacker, float amount) {
        return amount > 0 && !target.level().isClientSide && defended(target) ? amount * 0.5F : amount;
    }

    private static boolean harmful(net.minecraft.world.effect.MobEffectInstance effect) {
        return effect.getEffect().getCategory() == MobEffectCategory.HARMFUL;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity living) {
            DIRTY.add(living);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        LivingEntity wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel)) return;
        if (EQUIPPED.contains(wearer) || eligibleStack(event.getFrom(), event.getSlot())
                || eligibleStack(event.getTo(), event.getSlot())) {
            DIRTY.add(wearer);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof LivingEntity living) {
            DIRTY.remove(living);
            EQUIPPED.remove(living);
            ACTIVE.remove(living);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DIRTY.clear();
        EQUIPPED.clear();
        ACTIVE.clear();
    }

    private static void refreshEquipment(LivingEntity wearer) {
        int levels = total(wearer);
        if (levels >= DEFENSE_LEVEL) EQUIPPED.add(wearer);
        else EQUIPPED.remove(wearer);
        var gravity = wearer.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (gravity != null) {
            double factor = levels >= PASSIVE_LEVEL ? -0.05D * Math.min(8, levels) : 0D;
            var existing = gravity.getModifier(GRAVITY_ID);
            if (existing != null && existing.getAmount() != factor) gravity.removeModifier(GRAVITY_ID);
            if (factor != 0D && (existing == null || existing.getAmount() != factor)) {
                gravity.addTransientModifier(new AttributeModifier(GRAVITY_ID, "Void Shelter gravity", factor,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        LivingEntity wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel level)) return;
        // Stagger recovery from silent modifier/tag changes, including edits to inactive gear.
        if (DIRTY.remove(wearer) || (level.getGameTime() + wearer.getId()) % RECHECK_TICKS == 0
                || (EQUIPPED.contains(wearer) && (!wearer.isAlive() || wearer.isSpectator()))) {
            refreshEquipment(wearer);
        }
        if (!EQUIPPED.contains(wearer) || !lowHealth(wearer)) {
            ACTIVE.remove(wearer);
            return;
        }
        // Purge effects already active on entering the threshold, not only newly applied effects.
        for (var effect : wearer.getActiveEffects().stream().filter(VoidShelterModifier::harmful).toList()) {
            wearer.removeEffect(effect.getEffect());
        }
        if (ACTIVE.add(wearer)) feedback(wearer, 18);
        else if (wearer.tickCount % 10 == 0) particles(level, wearer, 3);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (!event.getEntity().level().isClientSide && harmful(event.getEffectInstance()) && defended(event.getEntity())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity wearer = event.getEntity();
        if (wearer.level().isClientSide || event.getAmount() <= 0 || TruePierce.applyingSlicesTo(wearer)
                || TruePierce.isSyntheticHurt() || !defended(wearer)) return;
        // No damage-tag exemptions: out-of-world, bypass armor and bypass resistance also use this event.
        event.setAmount(event.getAmount() * 0.5F);
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker != wearer
                && attacker == source.getEntity() && (source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) {
            double x = wearer.getX() - attacker.getX();
            double z = wearer.getZ() - attacker.getZ();
            if (x * x + z * z < 1.0E-6D) {
                Vec3 direction = wearer.getLookAngle();
                x = direction.x;
                z = direction.z;
            }
            attacker.knockback(1.1D, x, z);
            attacker.hurtMarked = true;
            feedback(wearer, 8);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity wearer
                && !wearer.level().isClientSide && defended(wearer)) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
            reflect(event.getProjectile(), wearer);
        }
    }

    /** Some custom projectiles omit Forge's impact event but still expose their projectile as the damage entity. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onProjectileDamage(LivingAttackEvent event) {
        LivingEntity wearer = event.getEntity();
        if (!wearer.level().isClientSide && event.getSource().getDirectEntity() instanceof Projectile projectile
                && defended(wearer)) {
            event.setCanceled(true);
            reflect(projectile, wearer);
        }
    }

    private static void reflect(Projectile projectile, LivingEntity wearer) {
        var data = projectile.getPersistentData();
        long time = wearer.level().getGameTime();
        if (data.hasUUID(REFLECTOR) && wearer.getUUID().equals(data.getUUID(REFLECTOR))
                && time - data.getLong(REFLECT_TIME) < 5) return;
        data.putUUID(REFLECTOR, wearer.getUUID());
        data.putLong(REFLECT_TIME, time);
        Entity oldOwner = projectile.getOwner();
        Vec3 velocity = projectile.getDeltaMovement().scale(-1D);
        if (velocity.lengthSqr() < 0.01D) {
            Vec3 away = projectile.position().subtract(wearer.getBoundingBox().getCenter()).normalize();
            velocity = (away.lengthSqr() > 0 ? away : wearer.getLookAngle()).scale(0.35D);
        }
        // Fishing hook ownership mutates Player.fishing; changing it would break both players' rods.
        if (!(projectile instanceof FishingHook)) projectile.setOwner(wearer);
        projectile.setDeltaMovement(velocity);
        if (projectile instanceof AbstractHurtingProjectile fireball) {
            Vec3 acceleration = velocity.normalize().scale(0.1D);
            fireball.xPower = acceleration.x;
            fireball.yPower = acceleration.y;
            fireball.zPower = acceleration.z;
        } else if (projectile instanceof ShulkerBullet bullet) {
            ((ReflectedHomingProjectile) bullet).tnl$voidShelterRetarget(oldOwner == wearer ? null : oldOwner, velocity);
        }
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        feedback(wearer, 10);
    }

    private static void feedback(LivingEntity wearer, int count) {
        if (wearer.level() instanceof ServerLevel level) {
            particles(level, wearer, count);
            level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    wearer.getSoundSource(), 0.8F, 0.65F);
        }
    }

    private static void particles(ServerLevel level, LivingEntity wearer, int count) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, wearer.getX(), wearer.getY() + wearer.getBbHeight() * 0.55D,
                wearer.getZ(), count, wearer.getBbWidth() * 0.6D, wearer.getBbHeight() * 0.35D,
                wearer.getBbWidth() * 0.6D, 0.03D);
    }
}
