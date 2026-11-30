package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/** Server-side dragon milestones. Facts earned before their parent are retained until it unlocks. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class DragonMilestones {
    private static final String STATE = "TnlDragonMilestones", COUNT = "tamed", PENDING = "pending";
    private static final ModifierId WAR = new ModifierId(TinkersNewlife.prefix("dragon_war"));
    private static final String BITE_PREY = "TnlMilestoneBitePrey", BITE_UNTIL = "TnlMilestoneBiteUntil";
    private DragonMilestones() {}

    public enum Goal {
        RECORDED("dragon_recorded", "dragon_taming_start"), EXPERT("dragon_expert", "dragon_recorded"),
        MASTER("dragon_master", "dragon_expert"), PIT("dragon_pit"), WAR("dragon_war"), MAGIC("dragon_magic"),
        BITE("dragon_bite"), IMMORTAL("dragon_immortal"), NEST("dragon_nest"), TRUEBLOOD("dragon_trueblood");
        final net.minecraft.resources.ResourceLocation id, parent;
        Goal(String id) { this(id, "dragon_recorded"); }
        Goal(String id, String parent) {
            this.id = TinkersNewlife.prefix("achievements/" + id);
            this.parent = TinkersNewlife.prefix("achievements/" + parent);
        }
        int bit() { return 1 << ordinal(); }
    }

    private static boolean valid(Player player) {
        return IntegrationLoader.isIceAndFire() && player instanceof ServerPlayer && !(player instanceof FakePlayer) && !player.isSpectator();
    }

    private static CompoundTag state(Player player) {
        var root = player.getPersistentData();
        var persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
        var state = persistent.getCompound(STATE);
        persistent.put(STATE, state);
        root.put(Player.PERSISTED_NBT_TAG, persistent);
        return state;
    }

    public static void earn(Player player, Goal goal) {
        if (!valid(player)) return;
        var sp = (ServerPlayer) player;
        var advancement = sp.serverLevel().getServer().getAdvancements().getAdvancement(goal.id);
        if (advancement == null || sp.getAdvancements().getOrStartProgress(advancement).isDone()) return;
        var data = state(sp);
        data.putInt(PENDING, data.getInt(PENDING) | goal.bit());
        settle(sp, data);
    }

    public static void tamed(Player player) {
        if (!valid(player)) return;
        var data = state(player);
        int count = Math.min(3, data.getInt(COUNT) + 1);
        data.putInt(COUNT, count);
        if (count == 3) earn(player, Goal.EXPERT);
    }

    private static final String RELEASED = "TnlMilestoneReleased";

    public static void released(Player owner, LivingEntity dragon) {
        dragon.getPersistentData().putBoolean(RELEASED, true);
        checkStats(owner, dragon);
    }

    @SubscribeEvent
    public static void releasedTick(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof TamableAnimal dragon)
                || !(dragon.level() instanceof net.minecraft.server.level.ServerLevel level)
                || (dragon.tickCount + dragon.getId()) % 20 != 0
                || !dragon.getPersistentData().getBoolean(RELEASED) || dragon.getOwnerUUID() == null) return;
        var owner = level.getServer().getPlayerList().getPlayer(dragon.getOwnerUUID());
        if (valid(owner)) checkStats(owner, dragon);
    }

    private static void checkStats(Player owner, LivingEntity dragon) {
        if (dragon.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 150
                && dragon.getAttributeValue(Attributes.ARMOR) >= 200 && dragon.getMaxHealth() >= 500) earn(owner, Goal.TRUEBLOOD);
    }

    private static void settle(ServerPlayer player, CompoundTag data) {
        var manager = player.serverLevel().getServer().getAdvancements();
        int pending = data.getInt(PENDING);
        for (Goal goal : Goal.values()) {
            if ((pending & goal.bit()) == 0) continue;
            var parent = manager.getAdvancement(goal.parent);
            var advancement = manager.getAdvancement(goal.id);
            if (parent != null && advancement != null && player.getAdvancements().getOrStartProgress(parent).isDone()) {
                player.getAdvancements().award(advancement, "unlock");
                pending &= ~goal.bit();
            }
        }
        data.putInt(PENDING, pending);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !valid(player)) return;
        var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(STATE);
        if (data.getInt(PENDING) != 0) settle(player, data);
        boolean checkWar = needsCheck(player, data, Goal.WAR);
        boolean checkRoster = needsCheck(player, data, Goal.RECORDED) || needsCheck(player, data, Goal.MASTER);
        if (!checkWar && !checkRoster) return;
        for (var stack : player.getInventory().items) checkStaff(player, stack, checkWar, checkRoster);
        checkStaff(player, player.getOffhandItem(), checkWar, checkRoster);
    }

    private static boolean needsCheck(ServerPlayer player, CompoundTag data, Goal goal) {
        if ((data.getInt(PENDING) & goal.bit()) != 0) return false;
        var advancement = player.serverLevel().getServer().getAdvancements().getAdvancement(goal.id);
        return advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void checkStaff(ServerPlayer player, net.minecraft.world.item.ItemStack stack, boolean war, boolean roster) {
        if (!(stack.getItem() instanceof DragonStaffItem)) return;
        var tool = ToolHelper.getToolStack(stack);
        if (tool == null) return;
        if (war && ToolHelper.getActiveModifierLevel(tool, WAR) > 0) earn(player, Goal.WAR);
        if (roster) DragonStaffHandler.checkRosterMilestones(player, tool);
    }

    public static void trackBite(TamableAnimal dragon, LivingEntity prey) {
        var data = dragon.getPersistentData();
        data.putUUID(BITE_PREY, prey.getUUID());
        data.putLong(BITE_UNTIL, dragon.level().getGameTime() + 100);
    }

    @SubscribeEvent(priority = EventPriority.MONITOR)
    public static void biteDeath(LivingDeathEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof TamableAnimal dragon)
                || !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || !(dragon.getControllingPassenger() instanceof ServerPlayer rider) || !dragon.isOwnedBy(rider)
                || event.getEntity().getVehicle() != dragon) return;
        var data = dragon.getPersistentData();
        if (!data.hasUUID(BITE_PREY) || !data.getUUID(BITE_PREY).equals(event.getEntity().getUUID())
                || dragon.level().getGameTime() > data.getLong(BITE_UNTIL)) return;
        try {
            if (((Number)dragon.getClass().getMethod("getAnimationTick").invoke(dragon)).intValue() > 55
                    && dragon.getClass().getMethod("getAnimation").invoke(dragon)
                    == dragon.getClass().getField("ANIMATION_SHAKEPREY").get(null)) earn(rider, Goal.BITE);
        } catch (ReflectiveOperationException ignored) { }
    }
}
