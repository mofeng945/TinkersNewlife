package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import io.redspace.ironsspellbooks.api.item.UpgradeData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.item.UpgradeOrbTypeData;
import io.redspace.ironsspellbooks.registries.UpgradeOrbTypeRegistry;
import io.redspace.ironsspellbooks.util.UpgradeUtils;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;

public final class IronSpellsOrbUpgrade {
    private IronSpellsOrbUpgrade() {}

    public static boolean isOrb(ItemStack stack) {
        return UpgradeOrbTypeData.has(stack);
    }

    public static ItemStack apply(ItemStack tool, ItemStack orb, RegistryAccess registries) {
        if (!Utils.canBeUpgraded(tool)) return ItemStack.EMPTY;
        UpgradeData upgrades = UpgradeData.getUpgradeData(tool);
        if (upgrades.getTotalUpgrades() >= ServerConfigs.MAX_UPGRADES.get()) return ItemStack.EMPTY;

        UpgradeOrbTypeData type = UpgradeOrbTypeData.get(orb);
        if (type == null) return ItemStack.EMPTY;
        return registries.registry(UpgradeOrbTypeRegistry.UPGRADE_ORB_REGISTRY_KEY)
                .flatMap(registry -> registry.getHolder(type.type()))
                .map(holder -> {
                    ItemStack result = tool.copyWithCount(1);
                    upgrades.addUpgrade(result, holder, UpgradeUtils.getRelevantEquipmentSlot(result));
                    return result;
                })
                .orElse(ItemStack.EMPTY);
    }
}
