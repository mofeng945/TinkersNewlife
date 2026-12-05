package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

public final class ArtificeSchool {
    public static final ResourceLocation ID = new ResourceLocation(TinkersNewlife.MOD_ID, "artifice");
    private static final DeferredRegister<SchoolType> SCHOOLS =
            DeferredRegister.create(SchoolRegistry.SCHOOL_REGISTRY_KEY, TinkersNewlife.MOD_ID);

    static {
        SCHOOLS.register(ID.getPath(), () -> new SchoolType(
                ID,
                TagKey.create(Registries.ITEM, new ResourceLocation(TinkersNewlife.MOD_ID, "artifice_focus")),
                Component.translatable("school.tinkersnewlife.artifice"),
                AttributeRegistry.EVOCATION_SPELL_POWER,
                AttributeRegistry.EVOCATION_MAGIC_RESIST,
                () -> SoundEvents.ENCHANTMENT_TABLE_USE,
                ResourceKey.create(Registries.DAMAGE_TYPE,
                        new ResourceLocation(TinkersNewlife.MOD_ID, "artifice_magic")),
                false, false));
    }

    private ArtificeSchool() {}

    public static void register(IEventBus bus) {
        SCHOOLS.register(bus);
    }
}
