package com.chonkzilla.chonkrecipes.flashlight;

import com.chonkzilla.chonkrecipes.client.FlashlightLights;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;

/**
 * Registers the flashlight upgrade and scans worn/held backpacks for an enabled one.
 * Isolated so the rest of the mod can load when Sophisticated Backpacks is absent.
 *
 * {@link #registerClient()} must only be called on the physical client; it is the
 * sole path that class-loads the lighting hook.
 */
public final class FlashlightUpgrades {
    public static DeferredItem<Item> FLASHLIGHT_UPGRADE;
    public static DeferredItem<Item> ADVANCED_FLASHLIGHT_UPGRADE;

    private FlashlightUpgrades() {
    }

    public static void registerItems(DeferredRegister.Items items) {
        FLASHLIGHT_UPGRADE = items.registerItem("flashlight_upgrade", FlashlightUpgradeItem::new);
        ADVANCED_FLASHLIGHT_UPGRADE = items.registerItem("advanced_flashlight_upgrade", AdvancedFlashlightUpgradeItem::new);
    }

    public static void registerClient() {
        FlashlightLights.setSourceFinder(FlashlightUpgrades::collectEnabledFlashlights);
    }

    private static void collectEnabledFlashlights(Player player, FlashlightLights.SourceSink sink) {
        // Scan every worn or held backpack: a player can carry the base flashlight in one and the
        // advanced one in another, and the stronger (advanced) light wins.
        boolean[] found = {false};
        boolean[] advanced = {false};
        PlayerInventoryProvider.get().runOnBackpacks(player, (stack, handlerName, identifier, slot) -> {
            if (!isWornOrHeld(player, handlerName, slot)) {
                return false;
            }
            IBackpackWrapper backpack = BackpackWrapper.fromStack(stack);
            UpgradeHandler upgrades = backpack.getUpgradeHandler();
            for (FlashlightUpgradeItem.Wrapper wrapper : upgrades.getTypeWrappers(FlashlightUpgradeItem.TYPE)) {
                if (wrapper.isEnabled()) {
                    found[0] = true;
                    if (wrapper.getUpgradeStack().getItem() instanceof AdvancedFlashlightUpgradeItem) {
                        advanced[0] = true;
                    }
                }
            }
            // Returning false keeps scanning the remaining backpacks.
            return false;
        });
        if (found[0]) {
            sink.accept(player, advanced[0]);
        }
    }

    /**
     * Worn (armor, curios, or any non-main-inventory handler) or held in a hand.
     * A backpack sitting unselected in the hotbar or backpack inventory does not count.
     */
    private static boolean isWornOrHeld(Player player, String handlerName, int slot) {
        if (PlayerInventoryProvider.OFFHAND_INVENTORY.equals(handlerName)) {
            return true;
        }
        if (PlayerInventoryProvider.ARMOR_INVENTORY.equals(handlerName)) {
            return true;
        }
        if (PlayerInventoryProvider.MAIN_INVENTORY.equals(handlerName)) {
            return slot == player.getInventory().getSelectedSlot();
        }
        // Curios, a dedicated backpack slot, or any other worn handler SB registered.
        return true;
    }
}
