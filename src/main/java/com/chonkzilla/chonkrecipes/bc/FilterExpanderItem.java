package com.chonkzilla.chonkrecipes.bc;

import java.util.function.Consumer;

import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Filter Expander: Shift+Right-click onto an existing BuildCraft Diamond Sorting Pipe
 * (item or fluid) to add 4 extra filter slots per side (9 -> 13 on all 6 sides).
 * One expander per pipe; drops back when the pipe is broken.
 */
public class FilterExpanderItem extends Item {
    public FilterExpanderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return tryAttach(stack, context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return tryAttach(context.getItemInHand(), context);
    }

    public static InteractionResult tryAttach(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof TilePipeHolder holder)) {
            return InteractionResult.PASS;
        }
        Pipe pipe = holder.getPipe();
        if (pipe == null || pipe == Pipe.EMPTY || !(pipe.getBehaviour() instanceof PipeBehaviourDiamond diamond)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ExpandedDiamondPipe expanded = (ExpandedDiamondPipe) diamond;
        if (expanded.chonkRecipes$isExpanded()) {
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_expander.already_expanded"));
            return InteractionResult.SUCCESS;
        }
        if (expanded.chonkRecipes$expand()) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, context.getClickedPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.7F, 1.15F);
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_expander.installed"));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable("item.chonk_recipes.filter_expander.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
