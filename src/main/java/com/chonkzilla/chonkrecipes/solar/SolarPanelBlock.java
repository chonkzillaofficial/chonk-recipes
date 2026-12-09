package com.chonkzilla.chonkrecipes.solar;

import java.util.List;
import java.util.function.Consumer;

import me.kenny.ic2r.api.tile.IWrenchAble;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import org.jspecify.annotations.Nullable;

/**
 * Solar panel block. Implements IC2R's {@link IWrenchAble} so the IC2R wrenches and the
 * Chonk Wrench pick it up (the panel has no facing, so right-click rotate does nothing).
 */
public class SolarPanelBlock extends BaseEntityBlock implements IWrenchAble {
    private final SolarPanelTier tier;

    public SolarPanelBlock(SolarPanelTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public SolarPanelTier tier() {
        return this.tier;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarPanelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, SolarPanels.BLOCK_ENTITY.get(), SolarPanelBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SolarPanelBlockEntity be) {
            player.openMenu(be);
        }
        return InteractionResult.SUCCESS;
    }

    // ---- IC2R IWrenchAble

    @Override
    public Direction getFacing(Level level, BlockPos pos) {
        return Direction.UP;
    }

    @Override
    public boolean setFacing(Level level, BlockPos pos, Direction facing, Player player) {
        return false;
    }

    @Override
    public boolean wrenchCanRemove(Level level, BlockPos pos, Player player) {
        return true;
    }

    /**
     * The panel with its stored energy. IC2R wrenches and the Chonk Wrench reach this; the block's own loot table
     * (pickaxe, explosions, anything else) drops a plain panel, so that way the stored energy is lost. The stored
     * energy rides in the item's block entity data, which vanilla applies again when the panel is placed.
     * The charge slot item is dropped by the block entity when the block goes away.
     */
    @Override
    public List<ItemStack> getWrenchDrops(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be, Player player, int fortune) {
        ItemStack stack = new ItemStack(this);
        if (be instanceof SolarPanelBlockEntity panel && panel.stored() > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putDouble(SolarPanelBlockEntity.ENERGY_KEY, panel.stored());
            stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(SolarPanels.BLOCK_ENTITY.get(), tag));
        }
        return List.of(stack);
    }

    /** EU stored in a panel item picked up with a wrench; 0 for a plain panel. */
    public static double storedEnergy(ItemStack stack) {
        TypedEntityData<BlockEntityType<?>> data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? 0 : data.copyTagWithoutId().getDoubleOr(SolarPanelBlockEntity.ENERGY_KEY, 0);
    }

    /** Item tooltip: day / night output and voltage. */
    public static void appendTooltip(SolarPanelTier tier, Consumer<Component> tooltip) {
        tooltip.accept(Component.translatable("tooltip.chonk_recipes.solar_panel.output", tier.dayOutput, tier.nightOutput).withStyle(ChatFormatting.GRAY));
        if (tier.packets > 1) {
            tooltip.accept(Component.translatable("tooltip.chonk_recipes.solar_panel.voltage_multi", tier.voltageName(), tier.packets, tier.maxPacket()).withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.accept(Component.translatable("tooltip.chonk_recipes.solar_panel.voltage", tier.voltageName(), tier.maxPacket()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.accept(Component.translatable("tooltip.chonk_recipes.solar_panel.buffer", tier.capacity).withStyle(ChatFormatting.GRAY));
    }

    /** Block item that shows the panel's stats. */
    public static class PanelItem extends net.minecraft.world.item.BlockItem {
        private final SolarPanelTier tier;

        public PanelItem(SolarPanelBlock block, Item.Properties properties) {
            super(block, properties);
            this.tier = block.tier();
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, display, tooltip, flag);
            appendTooltip(this.tier, tooltip);
            double stored = storedEnergy(stack);
            if (stored > 0) {
                tooltip.accept(Component.translatable("tooltip.chonk_recipes.solar_panel.stored", Math.round(stored), this.tier.capacity).withStyle(ChatFormatting.AQUA));
            }
        }
    }
}
