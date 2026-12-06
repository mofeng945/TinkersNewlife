package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class ArtificeSlime extends PathfinderMob {
    public ArtificeSlime(EntityType<? extends ArtificeSlime> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 1));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && onGround() && !getNavigation().isDone() && tickCount % 12 == 0) {
            jumpFromGround();
            playSound(SoundEvents.SLIME_JUMP_SMALL, .35F, 1.1F);
        }
    }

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
