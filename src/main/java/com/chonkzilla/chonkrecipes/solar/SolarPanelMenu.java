package com.chonkzilla.chonkrecipes.solar;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** Solar panel window: one charge slot for an EU item, synced output / status / buffer, the player inventory. */
public class SolarPanelMenu extends AbstractContainerMenu {
    public static final int CHARGE_X = 152;
    public static final int CHARGE_Y = 44;
    public static final int INVENTORY_Y = 84;

    private final @Nullable SolarPanelBlockEntity panel;
    private final ContainerData data;

    /** Client side. */
    public SolarPanelMenu(int id, Inventory inventory) {
        this(id, inventory, null, new SimpleContainer(1), new SimpleContainerData(SolarPanelBlockEntity.DATA_COUNT));
    }

    public SolarPanelMenu(int id, Inventory inventory, @Nullable SolarPanelBlockEntity panel, Container charge, ContainerData data) {
        super(SolarPanels.MENU.get(), id);
        this.panel = panel;
        this.data = data;
        this.addSlot(new Slot(charge, 0, CHARGE_X, CHARGE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SolarPanelBlockEntity.isChargeable(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
        this.addDataSlots(data);
    }

    public int output() {
        return this.data.get(0);
    }

    public int status() {
        return this.data.get(1);
    }

    public int stored() {
        return (this.data.get(2) & 0xFFFF) | (this.data.get(3) << 16);
    }

    public SolarPanelTier tier() {
        return SolarPanelTier.byOrdinal(this.data.get(4));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!this.moveItemStackTo(stack, 1, 37, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.slots.get(0).mayPlace(stack) || !this.moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.panel == null
            || (!this.panel.isRemoved() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(this.panel.getBlockPos())) <= 64.0);
    }
}
