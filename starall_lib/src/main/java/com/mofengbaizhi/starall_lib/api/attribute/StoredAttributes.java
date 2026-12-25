package com.mofengbaizhi.starall_lib.api.attribute;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.function.BiConsumer;

/** Evaluate a saved entity attribute with a caller-supplied modifier filter. */
public final class StoredAttributes {
    private StoredAttributes() {}

    public static double read(CompoundTag data, Attribute attribute, BiConsumer<Attribute, AttributeInstance> filter) {
        var id = ForgeRegistries.ATTRIBUTES.getKey(attribute);
        if (id == null) return attribute.getDefaultValue();
        for (Tag entry : data.getList("Attributes", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) entry;
            if (!id.toString().equals(tag.getString("Name"))) continue;
            var instance = new AttributeInstance(attribute, ignored -> {});
            instance.load(tag);
            filter.accept(attribute, instance);
            return instance.getValue();
        }
        return attribute.getDefaultValue();
    }
}
