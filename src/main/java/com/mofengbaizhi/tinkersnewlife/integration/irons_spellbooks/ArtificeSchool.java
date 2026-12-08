package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import io.redspace.ironsspellbooks.api.attribute.MagicPercentAttribute;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ArtificeSchool {
    public static final ResourceLocation ID = new ResourceLocation(TinkersNewlife.MOD_ID, "artifice");
    public static final TagKey<net.minecraft.world.item.Item> FOCUS =
            TagKey.create(Registries.ITEM, TinkersNewlife.prefix("artifice_focus"));
    private static final DeferredRegister<SchoolType> SCHOOLS =
            DeferredRegister.create(SchoolRegistry.SCHOOL_REGISTRY_KEY, TinkersNewlife.MOD_ID);

    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, TinkersNewlife.MOD_ID);
    public static final RegistryObject<Attribute> SPELL_POWER = registerAttribute("artifice_spell_power");
    public static final RegistryObject<Attribute> MAGIC_RESIST = registerAttribute("artifice_magic_resist");

    private static final DeferredRegister<io.redspace.ironsspellbooks.api.spells.AbstractSpell> SPELLS =
            DeferredRegister.create(io.redspace.ironsspellbooks.api.registry.SpellRegistry.SPELL_REGISTRY_KEY,
                    TinkersNewlife.MOD_ID);

    static {
        SPELLS.register("living_furnace", LivingFurnaceSpell::new);
        SPELLS.register("portable_tank", PortableTankSpell::new);
        SPELLS.register("melting_hell", MeltingHellSpell::new);
        SPELLS.register("slime_contraption", SlimeContraptionSpell::new);
        SPELLS.register("slime_trap", SlimeTrapSpell::new);
        SPELLS.register("tinkering_strike", TinkeringStrikeSpell::new);
        SPELLS.register("clay_double", ClayDoubleSpell::new);
        SPELLS.register("artifice_ward", ArtificeWardSpell::new);
        SPELLS.register("magma_cluster", MagmaClusterSpell::new);
        SPELLS.register("slime_cannon", SlimeCannonSpell::new);
        SCHOOLS.register(ID.getPath(), () -> new SchoolType(
                ID,
                FOCUS,
                Component.translatable("school.tinkersnewlife.artifice")
                        .withStyle(style -> style.withColor(0x96634B)),
                SPELL_POWER,
                MAGIC_RESIST,
                () -> SoundEvents.ANVIL_LAND,
                ResourceKey.create(Registries.DAMAGE_TYPE,
                        new ResourceLocation(TinkersNewlife.MOD_ID, "artifice_magic")),
                false, true));
    }

    private ArtificeSchool() {}

    public static void register(IEventBus bus) {
        com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeLearning.register(bus);
        ATTRIBUTES.register(bus);
        SCHOOLS.register(bus);
        SPELLS.register(bus);
        bus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, ArtificeSchool::orderScrolls);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(LivingFurnaceSpell::suppressAutomaticCooldown);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(SlimeTrapSpell::suppressRecallCooldown);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(SlimeTrapSpell::counter);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(TinkeringStrikeSpell::suppressCooldown);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(TinkeringStrikeSpell::tick);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ClayDoubleSpell::suppressCooldown);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(ClayDoubleSpell::tick);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                net.minecraftforge.eventbus.api.EventPriority.LOWEST, TinkeringStrikeSpell::queue);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap::preventDismount);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(MeltingHellDomain::tick);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(MeltingHellDomain::logout);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(MeltingHellDomain::suppressKnockback);
        var forgeBus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        forgeBus.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, ArtificeWardState::attack);
        forgeBus.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, ArtificeWardState::effect);
        forgeBus.addListener(ArtificeWardState::tick);
        forgeBus.addListener(ArtificeWardState::logout);
        forgeBus.addListener(MagmaClusterSpell::suppressCooldown);
        forgeBus.addListener(MagmaClusterSpell::tick);
        forgeBus.addListener(MagmaClusterSpell::logout);
        forgeBus.addListener(com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon::preventFlightDismount);
        bus.addListener(ArtificeSchool::addAttributes);
    }

    private static void orderScrolls(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != io.redspace.ironsspellbooks.registries.CreativeTabRegistry.SCROLLS_TAB.get()) return;
        var entries = event.getEntries();
        var stackVisibility = new java.util.LinkedHashMap<net.minecraft.world.item.ItemStack,
                net.minecraft.world.item.CreativeModeTab.TabVisibility>();
        for (var entry : entries) {
            var stack = entry.getKey();
            if (!stack.is(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get())) continue;
            var container = io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(stack);
            if (container != null && ID.equals(container.getSpellAtIndex(0).getSpell().getSchoolType().getId())) {
                stackVisibility.put(stack, entry.getValue());
            }
        }
        stackVisibility.forEach((stack, visibility) -> {
            entries.remove(stack);
            entries.put(stack, visibility);
        });
    }

    private static RegistryObject<Attribute> registerAttribute(String name) {
        return ATTRIBUTES.register(name, () ->
                new MagicPercentAttribute("attribute.tinkersnewlife." + name, 1D, -100D, 100D)
                        .setSyncable(true));
    }

    private static void addAttributes(EntityAttributeModificationEvent event) {
        for (var type : event.getTypes()) {
            event.add(type, SPELL_POWER.get());
            event.add(type, MAGIC_RESIST.get());
        }
    }
}
