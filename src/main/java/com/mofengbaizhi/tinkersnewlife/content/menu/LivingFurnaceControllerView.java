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
final class LivingFurnaceControllerView extends SmelteryBlockEntity {
    private final LivingFurnace furnace;
    private final LazyOptional<IItemHandler> input;
    private CompoundTag lastView;
    private boolean refreshing;

    LivingFurnaceControllerView(Level level, LivingFurnace furnace) {
        super(BlockPos.ZERO, TinkerSmeltery.smelteryController.get().defaultBlockState()
                .setValue(ControllerBlock.IN_STRUCTURE, true));
        this.furnace = furnace;
        setLevel(level);
        var inventory = level.isClientSide || furnace == null ? new SimpleContainer(1) : furnace.input;
        input = LazyOptional.of(() -> new InvWrapper(inventory));
        getMeltingInventory().resize(1, stack -> {});
        refreshTank();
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
            tank.setCapacity(LivingFurnace.capacity(view));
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

    void refreshHeat() {
        if (furnace == null) return;
        var module = getMeltingInventory().getModule(0);
        module.set(0, furnace.meltingProgress());
        module.set(1, furnace.meltingRequired());
        module.set(2, furnace.meltingTemperature());
        CompoundTag fuel = new CompoundTag();
        fuel.putInt("temperature", LivingFurnace.temperature(furnace.view()));
        getFuelModule().readFromTag(fuel);
    }

    void closeView() {
        input.invalidate();
    }
}
