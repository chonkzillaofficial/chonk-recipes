package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.gui.ContainerPipe;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.tile.item.IItemHandlerAdv;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.internal.pipe.IPipeHolder;
import buildcraft.transport.pipe.Pipe;

import javax.annotation.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;

/** 18 ghost filter slots (two rows of 9), four filter mode buttons and the Extraction ON/OFF switch. */
public class EngineeredDiamondPipeMenu extends ContainerPipe {
    public static final int BUTTON_TOGGLE = 0;
    public static final int BUTTON_MODE_BASE = 1;
    public static final int PLAYER_INV_Y = 116;
    public static final int FILTER_X = 8;
    public static final int FILTER_Y = 18;

    @Nullable
    public final PipeBehaviourEngineeredDiamondWood behaviour;
    private final DataSlot enabledData;
    private final DataSlot modeData;
    private final DataSlot filterData;

    public static EngineeredDiamondPipeMenu create(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        ContainerLevelAccess access = createLevelAccess(playerInventory, buf);
        EngineeredDiamondPipeMenu menu = access.evaluate(
            (level, pos) -> level.getBlockEntity(pos) instanceof IPipeHolder holder
                    && holder.getPipe() != Pipe.EMPTY
                    && holder.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredDiamondWood behaviour
                ? new EngineeredDiamondPipeMenu(containerId, playerInventory, new ItemHandlerSimple(PipeBehaviourEngineeredDiamondWood.FILTER_SLOTS), behaviour)
                : new EngineeredDiamondPipeMenu(containerId, playerInventory),
            null
        );
        return menu != null ? menu : new EngineeredDiamondPipeMenu(containerId, playerInventory);
    }

    /** Invalid (no pipe found) menu: closes itself on the client. */
    private EngineeredDiamondPipeMenu(int containerId, Inventory playerInventory) {
        super(playerInventory, EngineeredPipes.MENU_DIAMOND.get(), containerId, null);
        this.behaviour = null;
        this.enabledData = DataSlot.standalone();
        this.modeData = DataSlot.standalone();
        this.filterData = DataSlot.standalone();
        this.addDataSlot(this.enabledData);
        this.addDataSlot(this.modeData);
        this.addDataSlot(this.filterData);
        this.addFullPlayerInventory(PLAYER_INV_Y);
        this.closeInvalidClientMenu();
    }

    public EngineeredDiamondPipeMenu(int containerId, Inventory playerInventory, PipeBehaviourEngineeredDiamondWood behaviour) {
        this(containerId, playerInventory, behaviour.filters, behaviour);
    }

    public EngineeredDiamondPipeMenu(int containerId, Inventory playerInventory, IItemHandlerAdv filterInv, PipeBehaviourEngineeredDiamondWood behaviour) {
        super(playerInventory, EngineeredPipes.MENU_DIAMOND.get(), containerId, behaviour.pipe.getHolder());
        this.behaviour = behaviour;
        behaviour.pipe.getHolder().onPlayerOpen(playerInventory.player);
        this.enabledData = new DataSlot() {
            @Override
            public int get() {
                return behaviour.enabled ? 1 : 0;
            }

            @Override
            public void set(int value) {
                // Client copy only; the server changes state through clickMenuButton.
                behaviour.enabled = value != 0;
            }
        };
        this.modeData = new DataSlot() {
            @Override
            public int get() {
                return behaviour.filterMode.ordinal();
            }

            @Override
            public void set(int value) {
                behaviour.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.get(value);
            }
        };
        // Same encoding as BuildCraft's diamond wooden pipe: current filter, +128 when it is valid.
        this.filterData = new DataSlot() {
            @Override
            public int get() {
                return behaviour.filterValid ? behaviour.currentFilter + 128 : behaviour.currentFilter;
            }

            @Override
            public void set(int value) {
            }
        };
        this.addDataSlot(this.enabledData);
        this.addDataSlot(this.modeData);
        this.addDataSlot(this.filterData);
        this.addFullPlayerInventory(PLAYER_INV_Y);
        for (int i = 0; i < PipeBehaviourEngineeredDiamondWood.FILTER_SLOTS; i++) {
            this.addSlot(new SlotPhantom(filterInv, i, FILTER_X + (i % 9) * 18, FILTER_Y + (i / 9) * 18));
        }
    }

    public boolean isOn() {
        return this.enabledData.get() != 0;
    }

    public PipeBehaviourEngineeredDiamondWood.FilterMode getMode() {
        return PipeBehaviourEngineeredDiamondWood.FilterMode.get(this.modeData.get());
    }

    public int getCurrentFilter() {
        return this.filterData.get() % 128;
    }

    public boolean isFilterValid() {
        return this.filterData.get() >= 128;
    }

    /** Toggle and mode buttons arrive here through vanilla's menu-button packet (server side). */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.behaviour == null || player.level().isClientSide()) {
            return false;
        }
        if (id == BUTTON_TOGGLE) {
            this.behaviour.setEnabled(!this.behaviour.enabled);
            return true;
        }
        int mode = id - BUTTON_MODE_BASE;
        if (mode >= 0 && mode < 4) {
            this.behaviour.setFilterMode(PipeBehaviourEngineeredDiamondWood.FilterMode.get(mode));
            return true;
        }
        return false;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.behaviour != null) {
            this.behaviour.pipe.getHolder().onPlayerClose(player);
        }
    }
}
