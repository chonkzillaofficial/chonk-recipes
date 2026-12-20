package com.chonkzilla.chonkrecipes.flashlight;

import java.util.List;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.p3pp3rf1y.sophisticatedbackpacks.Config;
import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeItemBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeWrapperBase;

/**
 * A Sophisticated Backpacks upgrade that can be toggled on and off with the
 * backpack's existing upgrade-slot switches (including the numbered keybinds).
 */
public class FlashlightUpgradeItem extends UpgradeItemBase<FlashlightUpgradeItem.Wrapper> {
    public static final UpgradeType<Wrapper> TYPE = new UpgradeType<>(Wrapper::new);

    /** Base and Advanced flashlight upgrades conflict with each other: one flashlight per backpack. */
    static final List<IUpgradeItem.UpgradeConflictDefinition> CONFLICTS = List.of(
            new IUpgradeItem.UpgradeConflictDefinition(
                    item -> item instanceof FlashlightUpgradeItem,
                    0,
                    Component.translatable("gui.chonk_recipes.error.add.flashlight_exists")));

    public FlashlightUpgradeItem(Item.Properties properties) {
        super(Config.SERVER.maxUpgradesPerStorage, properties);
    }

    @Override
    public UpgradeType<Wrapper> getType() {
        return TYPE;
    }

    @Override
    public List<IUpgradeItem.UpgradeConflictDefinition> getUpgradeConflicts() {
        return CONFLICTS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, consumer, flag);
        consumer.accept(Component.translatable(tooltipKey()));
    }

    /** Lang key of the description line; the Advanced Flashlight Upgrade overrides it. */
    protected String tooltipKey() {
        return "item.chonk_recipes.flashlight_upgrade.tooltip";
    }

    public static class Wrapper extends UpgradeWrapperBase<Wrapper, FlashlightUpgradeItem> {
        public Wrapper(IStorageWrapper storageWrapper, ItemStack upgrade, java.util.function.Consumer<ItemStack> upgradeSaveHandler) {
            super(storageWrapper, upgrade, upgradeSaveHandler);
        }

        @Override
        public boolean hideSettingsTab() {
            // No extra settings: on/off is the backpack's standard upgrade-slot toggle.
            return true;
        }
    }
}
