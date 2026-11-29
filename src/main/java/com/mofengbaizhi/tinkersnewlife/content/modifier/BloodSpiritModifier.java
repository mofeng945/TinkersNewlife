package com.mofengbaizhi.tinkersnewlife.content.modifier;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID)
public final class BloodSpiritModifier extends Modifier implements ProjectileLaunchModifierHook {
    private static final ModifierId ID = new ModifierId(TinkersNewlife.prefix("blood_spirit"));
    private static final String RANK = "TnlBloodSpiritRank";

    @Override protected void registerHooks(ModuleHookMap.Builder builder) {
        builder.addHook(this, ModifierHooks.PROJECTILE_LAUNCH, ModifierHooks.PROJECTILE_SHOT, ModifierHooks.PROJECTILE_THROWN);
    }

    @Override public void onProjectileLaunch(IToolStackView tool, ModifierEntry entry, LivingEntity shooter,
            Projectile shot, AbstractArrow arrow, ModDataNBT data, boolean primary) {
        if (!tool.isBroken() && shooter instanceof ServerPlayer) {
            var nbt = shot.getPersistentData();
            nbt.putInt(RANK, Math.max(nbt.getInt(RANK), entry.getLevel()));
        }
    }

    public static double calculateDamage(double level, double bloodCost, double baseDamage) {
        double l = Math.max(0, level), h = Math.max(0, bloodCost);
        double g = l / (l + 10), f = h / (h + 20);
        return Math.max(0, baseDamage) * Math.min(2.20, 1 + .50 * g + .60 * f + .10 * g * f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hit(LivingDamageEvent event) {
        var source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player == event.getEntity()
                || !(event.getAmount() > 0) || !Float.isFinite(event.getAmount())) return;
        int rank;
        if (source.getDirectEntity() instanceof Projectile shot) {
            rank = shot.getPersistentData().getInt(RANK);
        } else if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            var tool = ToolHelper.getCombatTool(source, player);
            rank = tool == null || !tool.hasTag(slimeknights.tconstruct.common.TinkerTags.Items.RANGED)
                    ? 0 : ToolHelper.getActiveModifierLevel(tool, ID);
        } else return;
        if (rank <= 0) return;
        float before = player.getHealth();
        float proposed = Math.min(before, Math.max(1f, before - player.getMaxHealth() * .05f));
        player.setHealth(proposed);
        double cost = Math.max(0, before - player.getHealth());
        event.setAmount((float)calculateDamage(rank, cost, event.getAmount()));
        event.getEntity().addEffect(new MobEffectInstance(MobEffects.GLOWING, 100), player);
    }
}
