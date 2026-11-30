package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-side spellcasting for dragons released by the staff. No hard linkage to either mod. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonSpellMagic {
    private static final String ISS = "irons_spellbooks";
    private static final String MARK = "tinkersnewlife.dragon_spell_released";
    private static final String NEXT_CAST = "tinkersnewlife.dragon_spell_next_cast";
    private static final int COOLDOWN_TICKS = 12 * 20;
    private static final double RANGE_SQ = 32 * 32;
    private static final Set<String> ELEMENTAL = Set.of("fire", "ice", "lightning");
    private static final AttributeModifier DOUBLE_POWER = new AttributeModifier(
            UUID.fromString("6e8080ac-c52c-43b8-90a9-31fb3affe115"),
            "Released dragon spell power", 1, AttributeModifier.Operation.MULTIPLY_TOTAL);

    // These ISS onCast implementations spawn an owned, combat-only projectile without a player cast lifecycle.
    // No griefing, support, summon, recast or channel spells. Do not implicitly add spells from new ISS versions.
    private static final Map<String, String> ATTACKS = Map.of(
            "firebolt", "entity.spells.firebolt.FireboltProjectile",
            "icicle", "entity.spells.icicle.IcicleProjectile",
            "chain_lightning", "entity.spells.ChainLightning",
            "magic_missile", "entity.spells.magic_missile.MagicMissileProjectile",
            "blood_slash", "entity.spells.blood_slash.BloodSlashProjectile");
    private static final String ISS_PACKAGE = "io.redspace.ironsspellbooks.";
    private static final ThreadLocal<Spawn> SPAWN = new ThreadLocal<>();
    private static boolean warned;

    private DragonSpellMagic() {}

    /** {@code name} is an ISS translation key, left untranslated for the receiving client. */
    public record SpellChoice(ResourceLocation id, String name, int level) {}
    private record Equipped(SpellChoice choice, ResourceLocation school, Object spell) {}
    private static final class Spawn {
        final LivingEntity dragon;
        final String projectileClass;
        final boolean doubleDamage;
        boolean spawned;

        Spawn(LivingEntity dragon, String projectileClass, boolean doubleDamage) {
            this.dragon = dragon;
            this.projectileClass = projectileClass;
            this.doubleDamage = doubleDamage;
        }
    }

    public static void mark(LivingEntity dragon, boolean released) {
        if (dragon != null && dragon.level() instanceof ServerLevel level && level.getServer().isSameThread()
                && dragonSchool(dragon) != null) {
            if (released) dragon.getPersistentData().putBoolean(MARK, true);
            else dragon.getPersistentData().remove(MARK);
        }
    }

    /** List eligible entries even during cooldown, so tactical UI can still display the equipped choices. */
    public static List<SpellChoice> choices(ServerPlayer owner, LivingEntity dragon) {
        String school = eligible(owner, dragon);
        if (school == null) return List.of();
        Api api = api();
        if (api == null) return List.of();
        return equipped(api, owner, school).stream().map(Equipped::choice).toList();
    }

    /** Rechecks equipment, level, ownership, target and the shared cooldown on the server. */
    public static boolean cast(ServerPlayer owner, LivingEntity dragon, LivingEntity target, ResourceLocation spell) {
        String school = eligible(owner, dragon);
        if (school == null || spell == null || !ready(dragon) || !validTarget(owner, dragon, target)) return false;
        Api api = api();
        if (api == null) return false;
        for (Equipped entry : equipped(api, owner, school)) {
            if (entry.choice.id.equals(spell)) return castEquipped(api, dragon, target, entry, school);
        }
        return false;
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof TamableAnimal dragon) || !(dragon.level() instanceof ServerLevel level)
                || !dragon.getPersistentData().getBoolean(MARK) || dragon.getOwnerUUID() == null
                || (dragon.tickCount + dragon.getId()) % 10 != 0 || !ready(dragon)) return;
        LivingEntity target = dragon.getTarget();
        if (target == null) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(dragon.getOwnerUUID());
        String school = eligible(owner, dragon);
        if (school == null || !validTarget(owner, dragon, target)) return;
        Api api = api();
        if (api == null) return;
        List<Equipped> spells = equipped(api, owner, school);
        if (!spells.isEmpty()) {
            castEquipped(api, dragon, target, spells.get(dragon.getRandom().nextInt(spells.size())), school);
        }
    }

    private static String eligible(ServerPlayer owner, LivingEntity dragon) {
        if (owner == null || !(dragon instanceof TamableAnimal tame) || !(dragon.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || owner.level() != level || !owner.isAlive() || owner.isSpectator()
                || level.getServer().getPlayerList().getPlayer(owner.getUUID()) != owner
                || !dragon.getPersistentData().getBoolean(MARK) || !tame.isTame()
                || !owner.getUUID().equals(tame.getOwnerUUID()) || !dragon.isAlive() || dragon.isRemoved()
                || dragon.isPassenger() || dragon.isVehicle()) return null;
        return dragonSchool(dragon);
    }

    private static String dragonSchool(LivingEntity dragon) {
        var id = ForgeRegistries.ENTITY_TYPES.getKey(dragon.getType());
        if (id == null || !id.getNamespace().equals("iceandfire")) return null;
        return switch (id.getPath()) {
            case "fire_dragon" -> "fire";
            case "ice_dragon" -> "ice";
            case "lightning_dragon" -> "lightning";
            default -> null;
        };
    }

    private static boolean validTarget(ServerPlayer owner, LivingEntity dragon, LivingEntity target) {
        return target != null && target != owner && target != dragon && target.level() == dragon.level()
                && target.isAlive() && !target.isRemoved() && !target.isSpectator() && !target.isInvulnerable()
                && dragon.distanceToSqr(target) <= RANGE_SQ && dragon.hasLineOfSight(target)
                && dragon.canAttack(target) && !dragon.isAlliedTo(target) && !target.isAlliedTo(dragon)
                && !owner.isAlliedTo(target) && !target.isAlliedTo(owner)
                && (!(target instanceof OwnableEntity pet) || !owner.getUUID().equals(pet.getOwnerUUID()))
                && (!(target instanceof Player other) || owner.canHarmPlayer(other));
    }

    private static long time(LivingEntity dragon) {
        return ((ServerLevel) dragon.level()).getServer().overworld().getGameTime();
    }

    private static boolean ready(LivingEntity dragon) {
        return SPAWN.get() == null && time(dragon) >= dragon.getPersistentData().getLong(NEXT_CAST);
    }

    private static List<Equipped> equipped(Api api, ServerPlayer owner, String dragonSchool) {
        try {
            ItemStack stack = (ItemStack) api.book.invoke(null, owner);
            if (stack == null || stack.isEmpty() || !api.bookType.isInstance(stack.getItem())) return List.of();
            Object container = api.container.invoke(null, stack);
            if (container == null) return List.of();
            var found = new LinkedHashMap<ResourceLocation, Equipped>();
            for (Object slot : (List<?>) api.slots.invoke(container)) {
                Object spell = api.spell.invoke(slot);
                ResourceLocation id = (ResourceLocation) api.id.invoke(spell);
                if (!ISS.equals(id.getNamespace()) || !ATTACKS.containsKey(id.getPath())
                        || !(boolean) api.enabled.invoke(spell)) continue;
                ResourceLocation school = (ResourceLocation) api.schoolId.invoke(api.school.invoke(spell));
                if (ISS.equals(school.getNamespace()) && ELEMENTAL.contains(school.getPath())
                        && !dragonSchool.equals(school.getPath())) continue;
                int level = (int) api.level.invoke(slot);
                if (level <= 0) continue;
                Equipped entry = new Equipped(new SpellChoice(id, (String) api.name.invoke(spell), level), school, spell);
                found.merge(id, entry, (a, b) -> a.choice.level >= b.choice.level ? a : b);
            }
            return List.copyOf(found.values());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn(e);
            return List.of();
        }
    }

    private static boolean castEquipped(Api api, LivingEntity dragon, LivingEntity target, Equipped entry, String school) {
        boolean sameSchool = ISS.equals(entry.school.getNamespace()) && school.equals(entry.school.getPath());
        var attribute = sameSchool ? ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation(ISS, "spell_power")) : null;
        var power = attribute != null ? dragon.getAttribute(attribute) : null;
        float yaw = dragon.getYRot(), pitch = dragon.getXRot();
        boolean modified = false;
        Spawn spawn = null;
        try {
            Object data = api.magicData.newInstance();
            if (entry.choice.id.getPath().equals("chain_lightning")) {
                // The native pre-cast binds a ray-picked target; here a validated explicit target is already known.
                api.setCastData.invoke(data, api.targetData.newInstance(target));
            } else {
                Vec3 delta = target.getBoundingBox().getCenter().subtract(dragon.getEyePosition());
                if (delta.lengthSqr() < 1e-6) return false;
                dragon.setYRot((float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90);
                dragon.setXRot((float) (-Mth.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG));
            }
            if (power != null && power.getModifier(DOUBLE_POWER.getId()) == null) {
                double base = power.getValue();
                power.addTransientModifier(DOUBLE_POWER);
                modified = true;
                // A clamped attribute cannot supply the full multiplier; adjust this cast's projectile instead.
                if (Math.abs(power.getValue() - base * 2) > 1e-8) {
                    power.removeModifier(DOUBLE_POWER);
                    modified = false;
                }
            }
            spawn = new Spawn(dragon, ISS_PACKAGE + ATTACKS.get(entry.choice.id.getPath()), sameSchool && !modified);
            SPAWN.set(spawn);
            api.cast.invoke(entry.spell, dragon.level(), entry.choice.level, dragon, api.mobSource, data);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn(e);
        } finally {
            SPAWN.remove();
            if (modified) power.removeModifier(DOUBLE_POWER);
            dragon.setYRot(yaw);
            dragon.setXRot(pitch);
        }
        if (spawn == null || !spawn.spawned) return false;
        dragon.getPersistentData().putLong(NEXT_CAST, time(dragon) + COOLDOWN_TICKS);
        if (dragon instanceof TamableAnimal tame && tame.getOwner() instanceof ServerPlayer owner)
            DragonMilestones.earn(owner, DragonMilestones.Goal.MAGIC);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void projectileJoined(EntityJoinLevelEvent event) {
        Spawn spawn = SPAWN.get();
        if (spawn == null || !(event.getEntity() instanceof Projectile projectile)
                || event.getLevel() != spawn.dragon.level() || !projectile.getClass().getName().equals(spawn.projectileClass)
                || projectile.getOwner() != spawn.dragon) return;
        spawn.spawned = true;
        if (!spawn.doubleDamage) return;
        Api api = api();
        try {
            api.setDamage.invoke(projectile, (float) api.getDamage.invoke(projectile) * 2f);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn(e);
        }
    }

    private static Api api() {
        return ModList.get().isLoaded(ISS) ? OptionalApi.INSTANCE : null;
    }

    private static void warn(Throwable e) {
        if (!warned) {
            warned = true;
            TinkersNewlife.LOGGER.warn("Dragon spell casting could not use the installed Iron's Spells API", e);
        }
    }

    // Resolve lazily after Forge's mod-loaded guard. Names/signatures verified in installed ISS 3.16.3 and 3.16.4.
    private static final class OptionalApi {
        static final Api INSTANCE = load();

        private static Api load() {
            try {
                Class<?> container = type("api.spells.ISpellContainer"), spell = type("api.spells.AbstractSpell"),
                        slot = type("api.spells.SpellSlot"), source = type("api.spells.CastSource"),
                        data = type("api.magic.MagicData"), projectile = type("entity.spells.AbstractMagicProjectile");
                return new Api(type("api.item.ISpellbook"), type("api.util.Utils").getMethod("getPlayerSpellbookStack", Player.class),
                        container.getMethod("get", ItemStack.class), container.getMethod("getActiveSpells"),
                        slot.getMethod("getSpell"), slot.getMethod("getLevel"), spell.getMethod("getSpellResource"),
                        spell.getMethod("getComponentId"), spell.getMethod("isEnabled"), spell.getMethod("getSchoolType"),
                        type("api.spells.SchoolType").getMethod("getId"), data.getConstructor(),
                        type("capabilities.magic.TargetEntityCastData").getConstructor(LivingEntity.class),
                        data.getMethod("setAdditionalCastData", type("api.spells.ICastData")), source.getField("MOB").get(null),
                        spell.getMethod("onCast", Level.class, int.class, LivingEntity.class, source, data),
                        projectile.getMethod("getDamage"), projectile.getMethod("setDamage", float.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                warn(e);
                return null;
            }
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName(ISS_PACKAGE + name);
        }
    }

    private record Api(Class<?> bookType, Method book, Method container, Method slots, Method spell, Method level,
                       Method id, Method name, Method enabled, Method school, Method schoolId,
                       Constructor<?> magicData, Constructor<?> targetData, Method setCastData, Object mobSource,
                       Method cast, Method getDamage, Method setDamage) {}
}
