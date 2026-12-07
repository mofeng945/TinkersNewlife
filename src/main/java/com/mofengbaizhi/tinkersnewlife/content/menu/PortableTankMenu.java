package com.mofengbaizhi.tinkersnewlife.content.menu;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.controller.ControllerBlock;
import slimeknights.tconstruct.smeltery.block.entity.controller.SmelteryBlockEntity;
import slimeknights.tconstruct.smeltery.menu.HeatingStructureContainerMenu;

public final class PortableTankMenu extends HeatingStructureContainerMenu {
    private static final String KEY = "tnl_portable_tank";
    private final TankView view;
    private SimpleContainer waste;
    public static final int WASTE_X = 152;
    public static final int WASTE_Y = 46;

    public static void deposit(ServerPlayer player, int capacity, Iterable<FluidStack> fluids) {
        TankView destination = player.containerMenu instanceof PortableTankMenu menu
                ? menu.view : new TankView(player, capacity);
        capacity = Math.min(capacity, destination.capacity);
        for (FluidStack fluid : fluids) {
            int available = capacity - destination.getTank().getContained();
            if (available <= 0) break;
            FluidStack portion = fluid.copy();
            portion.setAmount(Math.min(available, portion.getAmount()));
            destination.getTank().fill(portion, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
    }

    public static boolean drainExact(ServerPlayer player, FluidStack request, FluidAction action) {
        if (request.isEmpty()) return false;
        TankView source = player.containerMenu instanceof PortableTankMenu menu
                ? menu.view : new TankView(player, 1);
        var tank = source.getTank();
        if (tank.drain(request, FluidAction.SIMULATE).getAmount() != request.getAmount()) return false;
        return !action.execute() || tank.drain(request, FluidAction.EXECUTE).getAmount() == request.getAmount();
    }

    public static void open(ServerPlayer player, int capacity) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider(
                (id, inventory, ignored) -> new PortableTankMenu(id, inventory, new TankView(player, capacity)),
                Component.translatable("spell.tinkersnewlife.portable_tank")), buf -> {
            buf.writeVarInt(capacity);
            buf.writeNbt(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY));
        });
    }

    public PortableTankMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, new TankView(inventory.player, data.readVarInt()));
        CompoundTag snapshot = data.readNbt();
        if (snapshot != null) view.readSnapshot(snapshot);
    }

    private PortableTankMenu(int id, Inventory inventory, TankView view) {
        super(id, inventory, view);
        this.view = view;
    }

    @Override
    public void addSubContainer(net.minecraft.world.inventory.AbstractContainerMenu container, boolean preferForShiftClick) {
        // The heating menu calls this hook before appending the player inventory.
        waste = new SimpleContainer(1);
        addSlot(new Slot(waste, 0, WASTE_X, WASTE_Y) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean mayPlace(ItemStack stack) { return !emptyContainer(stack).isEmpty(); }
        });
    }

    private static ItemStack emptyContainer(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        return FluidUtil.getFluidHandler(stack.copyWithCount(1)).map(handler -> {
            boolean drained = false;
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                FluidStack fluid = handler.getFluidInTank(tank).copy();
                if (fluid.isEmpty()) continue;
                if (handler.drain(fluid, FluidAction.EXECUTE).getAmount() != fluid.getAmount()) return ItemStack.EMPTY;
                drained = true;
            }
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                if (!handler.getFluidInTank(tank).isEmpty()) return ItemStack.EMPTY;
            }
            return drained ? handler.getContainer() : ItemStack.EMPTY;
        }).orElse(ItemStack.EMPTY);
    }

    @Override public void broadcastChanges() {
        if (waste != null && view != null && view.owner instanceof ServerPlayer player) {
            ItemStack empty = emptyContainer(waste.getItem(0));
            if (!empty.isEmpty()) {
                waste.setItem(0, empty);
                player.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1, 1);
            }
        }
        super.broadcastChanges();
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, waste);
    }

    public slimeknights.tconstruct.smeltery.block.entity.tank.SmelteryTank<?> fluidTank() {
        return view.getTank();
    }

    @Override public MenuType<?> getType() { return ModMenus.PORTABLE_TANK.get(); }
    @Override public boolean stillValid(Player player) { return player == view.owner && player.isAlive(); }

    @Override public boolean clickMenuButton(Player player, int button) {
        return stillValid(player) && button != 1 && button != 2 && super.clickMenuButton(player, button);
    }

    public void receiveSnapshot(CompoundTag snapshot) { view.readSnapshot(snapshot); }

    private static final class TankView extends SmelteryBlockEntity {
        private final Player owner;
        private final int capacity;
        TankView(Player owner, int capacity) {
            super(BlockPos.ZERO, TinkerSmeltery.smelteryController.get().defaultBlockState()
                    .setValue(ControllerBlock.IN_STRUCTURE, true));
            this.owner = owner;
            this.capacity = capacity;
            setLevel(owner.level());
            getMeltingInventory().resize(1, stack -> {});
            if (owner instanceof ServerPlayer) {
                readSnapshot(owner.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(KEY));
            } else {
                tank.setCapacity(capacity);
            }
        }

        void readSnapshot(CompoundTag snapshot) {
            tank.read(snapshot);
            tank.setCapacity(Math.max(capacity, tank.getFluids().stream().mapToInt(FluidStack::getAmount).sum()));
        }

        @Override public void notifyFluidsChanged(FluidChange change, FluidStack fluid) {
            if (!(owner instanceof ServerPlayer player)) return;
            tank.setCapacity(Math.max(capacity, tank.getFluids().stream().mapToInt(FluidStack::getAmount).sum()));
            CompoundTag snapshot = tank.write(new CompoundTag());
            var data = player.getPersistentData();
            var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
            persisted.put(KEY, snapshot);
            data.put(Player.PERSISTED_NBT_TAG, persisted);
            if (player.containerMenu instanceof PortableTankMenu menu && menu.view == this) {
                TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new com.mofengbaizhi.tinkersnewlife.network.PacketPortableTank(menu.containerId, snapshot));
            }
        }
    }
}
