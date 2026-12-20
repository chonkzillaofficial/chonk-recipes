package com.chonkzilla.chonkrecipes.flashlight;

import net.minecraft.world.item.Item;

/**
 * Advanced Flashlight Upgrade: same Sophisticated Backpacks upgrade behaviour as the
 * Flashlight Upgrade (upgrade slot, on/off switch and keybind, one flashlight per backpack),
 * but lights a much larger area around the player. It shares the base upgrade type so the
 * client scan finds both; the scan tells them apart by item.
 */
public class AdvancedFlashlightUpgradeItem extends FlashlightUpgradeItem {
    public AdvancedFlashlightUpgradeItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    protected String tooltipKey() {
        return "item.chonk_recipes.advanced_flashlight_upgrade.tooltip";
    }
}
