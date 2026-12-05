package com.mofengbaizhi.tinkersnewlife.content.menu;

import com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.controller.ControllerBlock;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.SmelteryBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.tank.ISmelteryTankHandler.FluidChange;
import slimeknights.tconstruct.smeltery.block.entity.tank.SmelteryTank;

import java.util.ArrayList;

/** Supplies the native smeltery menu with entity data without placing a controller block. */
public final class LivingFurnaceControllerView extends SmelteryBlockEntity {
    private final LivingFurnace furnace;
    private final LazyOptional<IItemHandler> input;
    private CompoundTag lastView;
    private boolean refreshing;

    public LivingFurnaceControllerView(Level level, LivingFurnace furnace, int slots) {
        super(BlockPos.ZERO, TinkerSmeltery.smelteryController.get().defaultBlockState()
                .setValue(ControllerBlock.IN_STRUCTURE, true));
        this.furnace = furnace;
        setLevel(level);
        int count = Math.max(1, Math.min(LivingFurnace.MAX_INPUT_SLOTS, slots));
        var inventory = level.isClientSide || furnace == null ? new SimpleContainer(count) {
            @Override public int getMaxStackSize() { return 1; }
        } : furnace.input;
        input = LazyOptional.of(() -> new InvWrapper(inventory) {
            @Override public int getSlotLimit(int slot) { return 1; }
        });
        getMeltingInventory().resize(count, stack -> {});
        refreshTank();
        displayFuel.set(0, 1000);
        displayFuel.set(1, 1000);
        displayFuel.set(2, furnace == null ? 1000 : LivingFurnace.temperature(furnace.view()));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, net.minecraft.core.Direction side) {
        return capability == ForgeCapabilities.ITEM_HANDLER ? input.cast() : super.getCapability(capability, side);
    }

    @Override
    public SmelteryTank<HeatingStructureBlockEntity> getTank() {
        refreshTank();
        return super.getTank();
    }

    void refreshTank() {
        if (furnace == null || refreshing) return;
        CompoundTag view = furnace.view();
        if (lastView == view) return;
        var fluids = view.getList("Fluids", 10);
        var layers = new ArrayList<FluidStack>(fluids.size());
        for (int i = 0; i < fluids.size(); i++) {
            layers.add(FluidStack.loadFluidStackFromNBT(fluids.getCompound(i)));
        }
        refreshing = true;
        try {
            // Existing fluid can exceed the new capacity after resummoning at lower spell power.
            // Keep it accessible while preventing any additional fill until drained below capacity.
            int occupied = layers.stream().mapToInt(FluidStack::getAmount).sum();
            tank.setCapacity(Math.max(LivingFurnace.capacity(view), occupied));
            tank.setFluids(layers);
            lastView = view;
        } finally {
            refreshing = false;
        }
    }

    @Override
    public void notifyFluidsChanged(FluidChange change, FluidStack fluid) {
        if (!refreshing && furnace != null && getLevel() != null && !getLevel().isClientSide) {
            furnace.replaceFluids(tank.getFluids());
            lastView = furnace.view();
        }
    }

    private final slimeknights.tconstruct.smeltery.block.entity.module.alloying.SmelteryAlloyTank alloyTank =
            new slimeknights.tconstruct.smeltery.block.entity.module.alloying.SmelteryAlloyTank(tank);
    private final slimeknights.tconstruct.smeltery.block.entity.module.alloying.MultiAlloyingModule alloyModule =
            new slimeknights.tconstruct.smeltery.block.entity.module.alloying.MultiAlloyingModule(this, alloyTank);

    public void alloy() {
        refreshTank();
        alloyTank.setTemperature(LivingFurnace.temperature(furnace.view()));
        alloyModule.clearCachedRecipes();
        boolean changed = false;
        refreshing = true;
        try {
            // Use the real capacity when checking whether a recipe's net output fits.
            tank.setCapacity(LivingFurnace.capacity(furnace.view()));
            if (!alloyModule.canAlloy()) return;
            changed = true;
            alloyModule.doAlloy();
        } finally {
            tank.setCapacity(Math.max(LivingFurnace.capacity(furnace.view()),
                    tank.getFluids().stream().mapToInt(FluidStack::getAmount).sum()));
            refreshing = false;
            if (changed) {
                furnace.replaceFluids(tank.getFluids());
                lastView = furnace.view();
            }
        }
    }

    void refreshHeat() {
        if (furnace == null) return;
        for (int slot = 0; slot < getMeltingInventory().getSlots(); slot++) {
            var module = getMeltingInventory().getModule(slot);
            module.set(0, furnace.meltingProgress(slot));
            module.set(1, furnace.meltingRequired(slot));
            module.set(2, furnace.meltingTemperature(slot));
        }
    }

    private final slimeknights.tconstruct.smeltery.block.entity.module.MultitankFuelModule displayFuel =
            new slimeknights.tconstruct.smeltery.block.entity.module.MultitankFuelModule(this, java.util.List::of) {
        @Override public FuelInfo getFuelInfo() {
            return FuelInfo.of(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000),
                    1000, getTemperature());
        }
    };

    @Override public slimeknights.tconstruct.smeltery.block.entity.module.MultitankFuelModule getFuelModule() {
        return displayFuel;
    }

    void closeView() {
        input.invalidate();
    }
}
