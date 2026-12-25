package com.mofengbaizhi.starall_lib.api.attribute;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import java.util.UUID;

/** The caller owns the UUID and decides when a modifier should be removed. */
public final class TransientAttributes {
    private TransientAttributes() {}

    public static void set(LivingEntity entity, Attribute attribute, UUID id, String name,
                           double value, AttributeModifier.Operation operation, boolean enabled) {
        if (attribute == null) return;
        var instance = entity.getAttribute(attribute);
        if (instance == null) return;
        var old = instance.getModifier(id);
        if (old != null) {
            if (enabled && old.getAmount() == value && old.getOperation() == operation) return;
            instance.removeModifier(id);
        }
        if (enabled) instance.addTransientModifier(new AttributeModifier(id, name, value, operation));
    }

    public static void bonus(LivingEntity entity, Attribute attribute, UUID id, String name, double value) {
        set(entity, attribute, id, name, value, AttributeModifier.Operation.ADDITION, value > 0);
    }
}
