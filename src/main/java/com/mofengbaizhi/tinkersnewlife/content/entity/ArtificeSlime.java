package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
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

import java.util.List;

public final class ArtificeSlime extends Slime {
    public ArtificeSlime(EntityType<? extends ArtificeSlime> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(goal -> true);
        // Vanilla registers its attack goal at priority 2.
        for (var goal : List.copyOf(goalSelector.getAvailableGoals())) {
            if (goal.getPriority() == 2) goalSelector.removeGoal(goal.getGoal());
        }
    }

    @Override protected ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.ARTIFICE_SLIME.get()));
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    @Override protected boolean isDealsDamage() { return false; }

    // Keep the default synced size of one and preserve the registered attributes on load.
    @Override public void setSize(int size, boolean resetHealth) {}

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive()) return InteractionResult.PASS;
        if (!level().isClientSide) {
            if (!player.getInventory().add(new ItemStack(ModItems.ARTIFICE_SLIME.get()))) return InteractionResult.PASS;
            playSound(SoundEvents.ITEM_PICKUP, .45F, 1.2F);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
