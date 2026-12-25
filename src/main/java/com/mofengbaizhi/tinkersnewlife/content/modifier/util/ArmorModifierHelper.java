package com.mofengbaizhi.tinkersnewlife.content.modifier.util;

import com.mofengbaizhi.starall_lib.api.attribute.ArmorTraits;
import com.mofengbaizhi.starall_lib.api.entity.PassiveEffect;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ArmorModifierHelper {
    private static final ArmorTraits<ToolStack, ModifierId> ARMOR = new ArmorTraits<>() {
        @Override protected ToolStack decode(ItemStack stack) { return ToolHelper.getToolStack(stack); }
        @Override protected boolean broken(ToolStack piece) { return piece.isBroken(); }
        @Override protected int level(ToolStack piece, ModifierId id) { return piece.getModifierLevel(id); }
    };
    private static final PassiveEffect PASSIVE = new PassiveEffect(240, 220, 20);
    private static final Map<String, ModifierId> ID_CACHE = new ConcurrentHashMap<>();

    public record PieceCounts(int first, int second, boolean hasModifiableArmor) {}

    public static PieceCounts countPieces(LivingEntity entity, ModifierId first, ModifierId second) {
        var counts = ARMOR.count(entity, first, second);
        return new PieceCounts(counts.first(), counts.second(), counts.present());
    }

    private static ModifierId getModifierId(String modifierId) {
        return ID_CACHE.computeIfAbsent(modifierId, id -> {
            String fullId = id.contains(":") ? id : TinkersNewlife.MOD_ID + ":" + id;
            return new ModifierId(new ResourceLocation(fullId));
        });
    }

    public static void addPassiveEffect(LivingEntity entity, MobEffect effect, int amplifier) {
        PASSIVE.maintain(entity, effect, amplifier);
    }

    public static boolean hasModifierOnArmor(LivingEntity entity, String modifierId) {
        return ARMOR.any(entity, getModifierId(modifierId));
    }

    public static int getTotalModifierLevelOnArmor(LivingEntity entity, String modifierId) {
        return ARMOR.total(entity, getModifierId(modifierId));
    }
}
