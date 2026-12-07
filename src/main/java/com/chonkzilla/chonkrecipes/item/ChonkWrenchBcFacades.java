package com.chonkzilla.chonkrecipes.item;

import buildcraft.lib.misc.InventoryUtil;
import buildcraft.silicon.plug.PluggableFacade;
import buildcraft.transport.internal.pluggable.PipePluggable;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Shift-right-click removes a BuildCraft facade from the clicked face of a
 * pipe, using the same sequence as
 * {@code BlockPipeHolder.removePluggable}: {@code replacePluggable(side, EMPTY)},
 * then {@code onRemove()}, then {@code addDrops(..., 0)}. Loaded only when
 * {@code buildcrafttransport} and {@code buildcraftsilicon} are present.
 */
public final class ChonkWrenchBcFacades {
    private ChonkWrenchBcFacades() {
    }

    /**
     * @return {@link InteractionResult#SUCCESS} when a facade on the clicked
     *         face was (or, on the client, will be) removed;
     *         {@link InteractionResult#PASS} when this click should fall
     *         through to existing wrench or block behaviour.
     */
    public static InteractionResult tryRemove(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof TilePipeHolder tile)) {
            return InteractionResult.PASS;
        }
        if (!tile.canPlayerInteract(player)) {
            return InteractionResult.PASS;
        }
        Direction face = context.getClickedFace();
        PipePluggable existing = tile.getPluggable(face);
        if (!(existing instanceof PluggableFacade)) {
            return InteractionResult.PASS;
        }

        ItemStack tool = context.getItemInHand();
        boolean electric = ElectricChonkWrenchItem.isElectric(tool);
        boolean creative = player.getAbilities().instabuild;
        if (!creative && electric && !ElectricChonkWrenchItem.canTakeEnergy(tool, 1.0)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        // Same calls, in the same order, as BlockPipeHolder.removePluggable.
        NonNullList<ItemStack> toDrop = NonNullList.create();
        PipePluggable removed = tile.replacePluggable(face, PipePluggable.EMPTY);
        if (removed == PipePluggable.EMPTY) {
            return InteractionResult.PASS;
        }
        removed.onRemove();
        if (!creative) {
            removed.addDrops(toDrop, 0);
            for (ItemStack stack : toDrop) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                giveBack(player, level, stack);
            }
            if (electric) {
                ElectricChonkWrenchItem.consumeEnergy(tool, 1.0, player);
            } else {
                tool.hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void giveBack(Player player, Level level, ItemStack stack) {
        if (player.addItem(stack) || stack.isEmpty()) {
            return;
        }
        InventoryUtil.drop(level, player.blockPosition(), stack);
    }
}
