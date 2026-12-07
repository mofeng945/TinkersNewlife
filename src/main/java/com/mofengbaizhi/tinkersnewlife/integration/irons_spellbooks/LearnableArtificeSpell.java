package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Artifice spells unlocked through the Artisan's Manuscript. */
public abstract class LearnableArtificeSpell extends AbstractSpell {
    @Override
    public final boolean requiresLearning() {
        return true;
    }

    @Override
    public final boolean isLearned(@Nullable Player player) {
        return !PacketArtificeLearningConfig.requiresLearning(player) || super.isLearned(player);
    }

    @Override
    public final boolean canBeCraftedBy(Player player) {
        return allowCrafting();
    }
}
