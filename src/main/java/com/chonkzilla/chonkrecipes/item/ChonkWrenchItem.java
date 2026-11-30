package com.chonkzilla.chonkrecipes.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * A single wrench that can rotate and dismantle IC2 machines and operate
 * BuildCraft blocks, when those mods are present. Rotate is free; dismantling
 * an IC2 machine costs 1 durability (same as the IC2 bronze wrench).
 *
 * Never swallows a click: returns SUCCESS only when something actually rotated,
 * otherwise PASS so block GUIs and BuildCraft's own wrench paths can run.
 */
public class ChonkWrenchItem extends Item {
    /**
     * IC2R 26.3.11 registers the bronze wrench with {@code .durability(120)}
     * in {@code me.kenny.ic2r.core.ref.items.Ic2rItemsTools} (from
     * {@code ic2r-neoforge-26.3.11.jar}). The Chonk Wrench is twice that.
     * Item components are not bound yet during our RegisterEvent, so this
     * cannot be read from a live {@code ItemStack} at registration time.
     * The smoke test still asserts {@code chonk wrench max == 2 * ic2r:wrench max}.
     */
    public static final int IC2R_26_3_11_BRONZE_WRENCH_DURABILITY = 120;
    public static final int DURABILITY = IC2R_26_3_11_BRONZE_WRENCH_DURABILITY * 2;
    /** Enchanting-table weight; Unbreaking is the only table enchantment this item accepts. */
    public static final int ENCHANTMENT_VALUE = 10;
    public static final float WRENCH_DESTROY_SPEED = 6.0F;

    public ChonkWrenchItem(Properties properties) {
        super(properties);
    }

    public static Item create(Properties properties) {
        boolean ic2 = ModList.get().isLoaded("ic2r");
        boolean bc = ModList.get().isLoaded("buildcraftlib");
        // Overlay and BC interfaces live on soft-loaded subclasses so this
        // base class still loads if either mod is missing.
        if (bc && ic2) {
            return ChonkWrenchItemBcIc2.create(properties);
        }
        if (bc) {
            return ChonkWrenchItemBc.create(properties);
        }
        if (ic2) {
            return ChonkWrenchItemIc2.create(properties);
        }
        return new ChonkWrenchItem(properties);
    }

    public InteractionResult tryWrenchUse(UseOnContext context) {
        if (ModList.get().isLoaded("ic2r")) {
            InteractionResult ic2 = ChonkWrenchIc2.tryRotate(context);
            if (ic2 == InteractionResult.SUCCESS) {
                return InteractionResult.SUCCESS;
            }
        }
        if (ModList.get().isLoaded("buildcraftlib")) {
            InteractionResult bc = ChonkWrenchItemBc.tryRotate(context);
            if (bc == InteractionResult.SUCCESS) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return tryWrenchUse(context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // Backup if a caller goes through useOn instead of onItemUseFirst.
        // When onItemUseFirst already returned SUCCESS, useOn is not invoked.
        return tryWrenchUse(context);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return ModList.get().isLoaded("ic2r") && ChonkWrenchIc2.isWrenchTarget(state);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return isCorrectToolForDrops(stack, state) ? WRENCH_DESTROY_SPEED : super.getDestroySpeed(stack, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.rotate"));
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.mine"));
    }
}
