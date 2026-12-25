package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.MagmaClusterBomb;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Entity types whose implementations directly extend Iron's Spells classes. */
public final class IronSpellsEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TinkersNewlife.MOD_ID);

    public static final RegistryObject<EntityType<MagmaClusterBomb>> MAGMA_CLUSTER_BOMB =
            ENTITIES.register("magma_cluster_bomb", () -> EntityType.Builder.of(
                    MagmaClusterBomb::new, MobCategory.MISC)
                    .sized(.65F, .65F).fireImmune().noSave().clientTrackingRange(12)
                    .updateInterval(1).build("tinkersnewlife:magma_cluster_bomb"));

    private IronSpellsEntities() {}
}
