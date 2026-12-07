package com.chonkzilla.chonkrecipes.item;

import java.util.function.Consumer;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import me.kenny.ic2r.api.item.ElectricItem;
import me.kenny.ic2r.api.item.IElectricItem;
import me.kenny.ic2r.api.item.IEnhancedOverlayProvider;
import me.kenny.ic2r.core.item.ElectricItemManager;
import me.kenny.ic2r.core.item.ElectricItemTooltipHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Electric Chonk Wrench: same actions as the Chonk Wrench, paid in EU
 * rather than durability. Values are copied from IC2R 26.3.11's
 * {@code ItemToolWrenchElectric} ({@code maxCharge = 12000}, {@code tier = 1},
 * {@code transferLimit = 250}, 100 EU per dismantle). Rotate is free.
 * Not enchantable (same as IC2's electric wrench).
 */
public class ElectricChonkWrenchItem extends ChonkWrenchItem implements IElectricItem, IEnhancedOverlayProvider {
    public static final double MAX_CHARGE = 12000.0;
    public static final int TIER = 1;
    public static final double TRANSFER_LIMIT = 250.0;
    /** EU drained by one lossless machine dismantle, matching IC2's electric wrench. */
    public static final double EU_PER_MINE = 100.0;

    public ElectricChonkWrenchItem(Properties properties) {
        super(properties);
    }

    public static Item create(Properties properties) {
        if (ModList.get().isLoaded("buildcraftlib")) {
            return ElectricChonkWrenchItemBc.create(properties);
        }
        return new ElectricChonkWrenchItem(properties);
    }

    public static boolean isElectric(ItemStack stack) {
        return ChonkRecipes.ELECTRIC_CHONK_WRENCH != null
            && !stack.isEmpty()
            && stack.is(ChonkRecipes.ELECTRIC_CHONK_WRENCH.get());
    }

    public static boolean canTakeEnergy(ItemStack stack, double mineUnits) {
        return ElectricItem.manager != null && ElectricItem.manager.getCharge(stack) >= mineUnits * EU_PER_MINE;
    }

    public static boolean consumeEnergy(ItemStack stack, double mineUnits, LivingEntity entity) {
        return ElectricItem.manager != null && ElectricItem.manager.use(stack, mineUnits * EU_PER_MINE, entity);
    }

    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        event.accept(ChonkRecipes.ELECTRIC_CHONK_WRENCH);
        if (ElectricItem.manager != null) {
            event.accept(ElectricItemManager.getCharged(ChonkRecipes.ELECTRIC_CHONK_WRENCH.get(), Double.POSITIVE_INFINITY));
        }
    }

    @Override
    public boolean canProvideEnergy(ItemStack stack) {
        return false;
    }

    @Override
    public double getMaxCharge(ItemStack stack) {
        return MAX_CHARGE;
    }

    @Override
    public int getTier(ItemStack stack) {
        return TIER;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return TRANSFER_LIMIT;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!isCorrectToolForDrops(stack, state) || !canTakeEnergy(stack, 1.0)) {
            return 1.0F;
        }
        return WRENCH_DESTROY_SPEED;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (ElectricItem.manager == null) {
            return 0;
        }
        return (int) Math.round(ElectricItem.manager.getChargeLevel(stack) * 13.0);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        double level = ElectricItem.manager == null ? 0.0 : ElectricItem.manager.getChargeLevel(stack);
        return Mth.hsvToRgb((float) (level / 3.0), 1.0F, 1.0F);
    }

    @Override
    public boolean providesEnhancedOverlay(Level level, BlockPos pos, Direction side, Player player, ItemStack stack) {
        return ChonkWrenchIc2.isWrenchTarget(level.getBlockState(pos));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        ElectricItemTooltipHandler.addTooltip(stack, tooltip);
        tooltip.accept(Component.translatable("item.chonk_recipes.electric_chonk_wrench.tooltip.rotate"));
        tooltip.accept(Component.translatable("item.chonk_recipes.electric_chonk_wrench.tooltip.mine"));
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.compatible"));
        tooltip.accept(Component.translatable("item.chonk_recipes.chonk_wrench.tooltip.facade"));
    }
}
