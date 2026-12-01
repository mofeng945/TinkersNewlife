package com.mofengbaizhi.tinkersnewlife.content.unlock;

import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;

public final class ChestManualRewards {
    private ChestManualRewards() {}

    private static final Set<ResourceLocation> bastionTables = Set.of(new ResourceLocation("chests/bastion_bridge"),
            new ResourceLocation("chests/bastion_hoglin_stable"), new ResourceLocation("chests/bastion_other"),
            new ResourceLocation("chests/bastion_treasure"));
    private static final ResourceLocation endCityTable = new ResourceLocation("chests/end_city_treasure");

    public static void grant(ServerLevel level, BlockPos pos, ServerPlayer player, ResourceLocation lootId, Container container) {

        if (lootId == null) return;
        var structures = level.structureManager();
        FlyingSwordUnlock.Manual manual;
        if (bastionTables.contains(lootId) && structures.getStructureWithPieceAt(pos, BuiltinStructures.BASTION_REMNANT).isValid()) {
            manual = FlyingSwordUnlock.Manual.FLYING_SWORD;
        } else if (endCityTable.equals(lootId) && structures.getStructureWithPieceAt(pos, BuiltinStructures.END_CITY).isValid()) {
            manual = FlyingSwordUnlock.Manual.TANG_HENG_DAO;
        } else if (new ResourceLocation("chests/nether_bridge").equals(lootId) && structures.getStructureWithPieceAt(pos, BuiltinStructures.FORTRESS).isValid()) {
            manual = FlyingSwordUnlock.Manual.LONG_SHORT_BLADE;
        } else return;
        if (!FlyingSwordUnlock.claimChestPage(player, manual)) return;
        ItemStack page = new ItemStack(switch (manual) {
            case FLYING_SWORD -> ModItems.ANCIENT_CULTIVATION_PAGE.get();
            case TANG_HENG_DAO -> ModItems.ANCIENT_WEAPON_MANUAL.get();
            case LONG_SHORT_BLADE -> ModItems.ANCIENT_ASSASSINATION_MANUAL.get();
            case DRAGON_STAFF -> throw new IllegalStateException("Not a chest manual");
        });
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).isEmpty()) {
                container.setItem(i, page);
                return;
            }
        }
        // Modded loot may occupy every slot. Preserve the chest loot and still deliver the guaranteed page.
        player.addItem(page);
        if (!page.isEmpty()) player.drop(page, false);
    }
}
