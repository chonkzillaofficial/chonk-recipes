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

public class ObsidianDiamondMenu extends ContainerPipe {
    public static final int BUTTON_WHITE_LIST = 0;
    public static final int BUTTON_BLACK_LIST = 1;

    @Nullable
    public final PipeBehaviourObsidianDiamond behaviour;
    private final DataSlot modeData;

    public static ObsidianDiamondMenu create(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        ContainerLevelAccess access = createLevelAccess(playerInventory, buf);
        ObsidianDiamondMenu menu = access.evaluate(
            (level, pos) -> level.getBlockEntity(pos) instanceof IPipeHolder holder
                    && holder.getPipe() != Pipe.EMPTY
                    && holder.getPipe().getBehaviour() instanceof PipeBehaviourObsidianDiamond behaviour
                ? new ObsidianDiamondMenu(containerId, playerInventory, new ItemHandlerSimple(PipeBehaviourObsidianDiamond.FILTER_SLOTS), behaviour)
                : new ObsidianDiamondMenu(containerId, playerInventory),
            null
        );
        return menu != null ? menu : new ObsidianDiamondMenu(containerId, playerInventory);
    }

    /** Invalid (no pipe found) menu: closes itself on the client. */
    private ObsidianDiamondMenu(int containerId, Inventory playerInventory) {
        super(playerInventory, ObsidianDiamondPipes.MENU.get(), containerId, null);
        this.behaviour = null;
        this.modeData = DataSlot.standalone();
        this.addDataSlot(this.modeData);
        this.addFullPlayerInventory(79);
        this.closeInvalidClientMenu();
    }

    public ObsidianDiamondMenu(int containerId, Inventory playerInventory, IItemHandlerAdv filterInv, PipeBehaviourObsidianDiamond behaviour) {
        super(playerInventory, ObsidianDiamondPipes.MENU.get(), containerId, behaviour.pipe.getHolder());
        this.behaviour = behaviour;
        behaviour.pipe.getHolder().onPlayerOpen(playerInventory.player);
        this.modeData = new DataSlot() {
            @Override
            public int get() {
                return behaviour.filterMode.ordinal();
            }

            @Override
            public void set(int value) {
                behaviour.filterMode = PipeBehaviourObsidianDiamond.FilterMode.get(value);
            }
        };
        this.addDataSlot(this.modeData);
        this.addFullPlayerInventory(79);
        for (int i = 0; i < PipeBehaviourObsidianDiamond.FILTER_SLOTS; i++) {
            this.addSlot(new SlotPhantom(filterInv, i, 8 + i * 18, 18));
        }
    }

    public PipeBehaviourObsidianDiamond.FilterMode getMode() {
        return PipeBehaviourObsidianDiamond.FilterMode.get(this.modeData.get());
    }

    /** Whitelist / blacklist buttons arrive here through vanilla's menu-button packet (server side). */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.behaviour == null || player.level().isClientSide()) {
            return false;
        }
        if (id == BUTTON_WHITE_LIST || id == BUTTON_BLACK_LIST) {
            this.behaviour.setFilterMode(PipeBehaviourObsidianDiamond.FilterMode.get(id));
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
