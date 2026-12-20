package com.chonkzilla.chonkrecipes.network;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.gui.MenuBC_Neptune;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.compat.neoforge263.items.IItemHandlerModifiable;
import buildcraft.lib.tile.item.IItemHandlerAdv;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Client -> server: put a ghost item (for example one dragged from JEI) into a phantom filter slot
 * of the menu the player currently has open. The server checks that the menu id matches the open
 * menu, the menu is still valid for the player, the slot index is in range and the slot is a
 * BuildCraft phantom slot whose handler accepts the stack, then stores a single-item copy.
 */
public record SetPhantomFilterPayload(int containerId, int slotIndex, ItemStack stack) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SetPhantomFilterPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "set_phantom_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetPhantomFilterPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SetPhantomFilterPayload::containerId,
        ByteBufCodecs.VAR_INT, SetPhantomFilterPayload::slotIndex,
        ItemStack.OPTIONAL_STREAM_CODEC, SetPhantomFilterPayload::stack,
        SetPhantomFilterPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Optional: a client or server without this packet can still connect.
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToServer(TYPE, STREAM_CODEC, SetPhantomFilterPayload::handle);
    }

    private static void handle(SetPhantomFilterPayload payload, IPayloadContext context) {
        Player player = context.player();
        apply(player, payload.containerId, payload.slotIndex, payload.stack);
    }

    /** Returns true when the filter slot was set. */
    public static boolean apply(Player player, int containerId, int slotIndex, ItemStack stack) {
        if (player == null || !ModList.get().isLoaded("buildcraftlib")) {
            return false;
        }
        return Bc.apply(player, containerId, slotIndex, stack);
    }

    /** BuildCraft classes are only touched when BuildCraft Lib is loaded. */
    private static final class Bc {
        static boolean apply(Player player, int containerId, int slotIndex, ItemStack stack) {
            AbstractContainerMenu menu = player.containerMenu;
            if (menu == null || menu.containerId != containerId || !(menu instanceof MenuBC_Neptune)
                || !menu.stillValid(player) || slotIndex < 0 || slotIndex >= menu.slots.size() || stack.isEmpty()) {
                return false;
            }
            Slot slot = menu.slots.get(slotIndex);
            if (!(slot instanceof SlotPhantom phantom) || !slot.isActive()) {
                return false;
            }
            IItemHandlerAdv handler = phantom.itemHandler;
            if (!(handler instanceof IItemHandlerModifiable modifiable)) {
                return false;
            }
            ItemStack copy = stack.copyWithCount(1);
            if (!handler.canSet(phantom.handlerIndex, copy)) {
                return false;
            }
            modifiable.setStackInSlot(phantom.handlerIndex, copy);
            slot.setChanged();
            menu.broadcastChanges();
            return true;
        }
    }
}
