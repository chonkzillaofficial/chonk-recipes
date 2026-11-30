package com.chonkzilla.chonkrecipes.item;

import buildcraft.lib.internal.tool.IToolWrench;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.HitResult;

/**
 * Adds BuildCraft's {@link IToolWrench} so {@code WrenchUtil.isWrench} recognises
 * the electric Chonk Wrench. Loaded only when {@code buildcraftlib} is present.
 */
public class ElectricChonkWrenchItemBc extends ElectricChonkWrenchItem implements IToolWrench {
    public ElectricChonkWrenchItemBc(Properties properties) {
        super(properties);
    }

    public static Item create(Properties properties) {
        return new ElectricChonkWrenchItemBc(properties);
    }

    @Override
    public boolean canWrench(Player player, InteractionHand hand, ItemStack stack, HitResult hit) {
        return true;
    }

    @Override
    public void wrenchUsed(Player player, InteractionHand hand, ItemStack stack, HitResult hit) {
        player.swing(hand, SwingAnimation.DEFAULT, true);
    }
}
