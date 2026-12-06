package com.mofengbaizhi.tinkersnewlife.content.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.registries.ForgeRegistries;

public enum ArtificeSlimeCrystal {
    EARTH("earth_slime", "earth_slime", 1),
    SKY("sky_slime", "sky_slime", 2),
    ICHOR("ichor", "ichor_slime", 4),
    ENDER("ender_slime", "ender_slime", 5);

    private static final ArtificeSlimeCrystal[] TYPES = values();
    private final TagKey<Fluid> fluid;
    private final ResourceLocation crystal;
    private final int growth;

    ArtificeSlimeCrystal(String fluid, String crystal, int growth) {
        this.fluid = TagKey.create(Registries.FLUID, new ResourceLocation("tconstruct", fluid));
        this.crystal = new ResourceLocation("tconstruct", crystal + "_crystal");
        this.growth = growth;
    }

    public int growth() { return growth; }

    public static ItemStack stack(int id) {
        if (id < 0 || id >= TYPES.length) return ItemStack.EMPTY;
        var item = ForgeRegistries.ITEMS.getValue(TYPES[id].crystal);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    static ArtificeSlimeCrystal fromFluid(FluidState state) {
        for (var type : TYPES) if (state.is(type.fluid)) return type;
        return null;
    }

    static ArtificeSlimeCrystal fromItem(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        for (var type : TYPES) if (type.crystal.equals(id)) return type;
        return null;
    }
}
