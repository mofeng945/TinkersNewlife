package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.starall_lib.api.progression.RankTable;
import com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Artifice spells unlocked through the Artisan's Manuscript. */
public abstract class LearnableArtificeSpell extends AbstractSpell {
    protected static final RankTable<SpellRarity> STANDARD_INKS = new RankTable<>(java.util.List.of(
            SpellRarity.COMMON, SpellRarity.UNCOMMON, SpellRarity.RARE, SpellRarity.EPIC, SpellRarity.LEGENDARY));
    protected static final RankTable<SpellRarity> RARE_INKS = new RankTable<>(java.util.List.of(
            SpellRarity.RARE, SpellRarity.EPIC, SpellRarity.LEGENDARY));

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
