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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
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

    /**
     * True for a vanilla (or vanilla-like) chest half that is joined into a
     * double chest. Any block with {@code ChestType} counts, including trapped
     * chests and copper chests. Used so neither IC2 nor BuildCraft rotates and
     * splits the pair.
     */
    public static boolean isConnectedDoubleChest(BlockState state) {
        return state.hasProperty(BlockStateProperties.CHEST_TYPE)
            && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE;
    }

    public InteractionResult tryWrenchUse(UseOnContext context) {
        // Refuse before IC2/BC: BuildCraft's VanillaRotationHandlers.rotateChest
        // will otherwise turn one half (or flip facings without swapping TYPE)
        // and split a double chest. PASS leaves the click unconsumed so the
        // chest GUI can still open.
        BlockState clicked = context.getLevel().getBlockState(context.getClickedPos());
        if (isConnectedDoubleChest(clicked)) {
            return InteractionResult.PASS;
        }
        // Shift-right-click a facade on the clicked face of a BC pipe first,
        // so we never fall through into rotate / pipe activation when a facade
        // is there. Clicks on faces without a facade still PASS.
        if (ModList.get().isLoaded("buildcrafttransport") && ModList.get().isLoaded("buildcraftsilicon")) {
            InteractionResult facade = ChonkWrenchBcFacades.tryRemove(context);
            if (facade == InteractionResult.SUCCESS) {
                return InteractionResult.SUCCESS;
            }
        }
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
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.compatible"));
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.facade"));
    }
}
