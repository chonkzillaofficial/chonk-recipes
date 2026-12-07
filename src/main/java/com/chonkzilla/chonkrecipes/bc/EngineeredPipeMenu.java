package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.gui.ContainerPipe;
import buildcraft.transport.internal.pipe.IPipeHolder;
import buildcraft.transport.pipe.Pipe;

import javax.annotation.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

/** On/off switch only; no slots. */
public class EngineeredPipeMenu extends ContainerPipe {
    public static final int BUTTON_TOGGLE = 0;

    @Nullable
    public final PipeBehaviourEngineeredWood behaviour;
    private final DataSlot enabledData;

    public static EngineeredPipeMenu create(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        ContainerLevelAccess access = createLevelAccess(playerInventory, buf);
        EngineeredPipeMenu menu = access.evaluate(
            (level, pos) -> level.getBlockEntity(pos) instanceof IPipeHolder holder
                    && holder.getPipe() != Pipe.EMPTY
                    && holder.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredWood behaviour
                ? new EngineeredPipeMenu(containerId, playerInventory, behaviour)
                : new EngineeredPipeMenu(containerId, playerInventory),
            null
        );
        return menu != null ? menu : new EngineeredPipeMenu(containerId, playerInventory);
    }

    /** Invalid (no pipe found) menu: closes itself on the client. */
    private EngineeredPipeMenu(int containerId, Inventory playerInventory) {
        super(playerInventory, EngineeredPipes.MENU.get(), containerId, null);
        this.behaviour = null;
        this.enabledData = DataSlot.standalone();
        this.addDataSlot(this.enabledData);
        this.closeInvalidClientMenu();
    }

    public EngineeredPipeMenu(int containerId, Inventory playerInventory, PipeBehaviourEngineeredWood behaviour) {
        super(playerInventory, EngineeredPipes.MENU.get(), containerId, behaviour.pipe.getHolder());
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
        this.addDataSlot(this.enabledData);
    }

    public boolean isOn() {
        return this.enabledData.get() != 0;
    }

    /** The toggle arrives here through vanilla's menu-button packet (server side). */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.behaviour == null || player.level().isClientSide()) {
            return false;
        }
        if (id == BUTTON_TOGGLE) {
            this.behaviour.setEnabled(!this.behaviour.enabled);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.behaviour != null) {
            this.behaviour.pipe.getHolder().onPlayerClose(player);
        }
    }
}
