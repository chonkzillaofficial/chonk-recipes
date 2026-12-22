package com.chonkzilla.chonkrecipes.bc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.chonkzilla.chonkrecipes.bc.SavedPipeFilters.PipeFilterType;

import buildcraft.transport.internal.pipe.IFlowFluid;
import buildcraft.transport.internal.pipe.IFlowItems;
import buildcraft.transport.internal.pipe.IPipeHolder.PipeMessageReceiver;
import buildcraft.transport.internal.pipe.PipeBehaviour;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondFluid;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondItem;
import buildcraft.transport.pipe.behaviour.PipeBehaviourEmzuli;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Filter Copier: reusable handheld tool for copying and pasting filter configurations
 * across compatible BuildCraft and Chonk Recipes filtered pipes.
 *
 * - Shift+Right-click a compatible pipe: copy its filters (and mode/colours) onto this item.
 * - Right-click (no shift) a compatible pipe: paste the saved filters into it.
 * - Shift+Right-click in air: clear saved filters.
 */
public class FilterCopierItem extends Item {
    public FilterCopierItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return handleBlockClick(stack, context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return handleBlockClick(context.getItemInHand(), context);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.has(PipeUtilities.SAVED_PIPE_FILTERS.get())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            stack.remove(PipeUtilities.SAVED_PIPE_FILTERS.get());
            level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 0.85F);
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_copier.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult handleBlockClick(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof TilePipeHolder holder)) {
            return InteractionResult.PASS;
        }
        Pipe pipe = holder.getPipe();
        if (pipe == null || pipe == Pipe.EMPTY) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            return copyFromPipe(stack, holder, pipe, player, level, context);
        }
        return pasteToPipe(stack, holder, pipe, player, level, context);
    }

    public static PipeFilterType detectType(Pipe pipe) {
        if (pipe == null || pipe == Pipe.EMPTY) {
            return null;
        }
        PipeBehaviour beh = pipe.getBehaviour();
        if (beh instanceof PipeBehaviourDiamondItem) {
            return PipeFilterType.DIAMOND_ITEM;
        }
        if (beh instanceof PipeBehaviourDiamondFluid) {
            return PipeFilterType.DIAMOND_FLUID;
        }
        if (beh instanceof PipeBehaviourEngineeredDiamondWood) {
            if (pipe.getFlow() instanceof IFlowFluid) {
                return PipeFilterType.ENGINEERED_DIAMOND_FLUID;
            }
            if (pipe.getFlow() instanceof IFlowItems) {
                return PipeFilterType.ENGINEERED_DIAMOND_ITEM;
            }
        }
        if (beh instanceof PipeBehaviourWoodDiamond) {
            if (pipe.getFlow() instanceof IFlowFluid) {
                return PipeFilterType.WOOD_DIAMOND_FLUID;
            }
            if (pipe.getFlow() instanceof IFlowItems) {
                return PipeFilterType.WOOD_DIAMOND_ITEM;
            }
        }
        if (beh instanceof PipeBehaviourEmzuli) {
            return PipeFilterType.EMZULI;
        }
        if (beh instanceof PipeBehaviourObsidianDiamond) {
            return PipeFilterType.OBSIDIAN_DIAMOND;
        }
        return null;
    }

    private static InteractionResult copyFromPipe(ItemStack stack, TilePipeHolder holder, Pipe pipe, Player player, Level level, UseOnContext context) {
        PipeFilterType type = detectType(pipe);
        if (type == null) {
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_copier.unsupported"));
            return InteractionResult.SUCCESS;
        }

        SavedPipeFilters saved = readFilters(pipe, type);
        stack.set(PipeUtilities.SAVED_PIPE_FILTERS.get(), saved);
        int count = saved.nonEmptyCount();
        Component typeName = Component.translatable(type.translationKey);
        Component msg = count == 1
            ? Component.translatable("message.chonk_recipes.filter_copier.copied_one", typeName)
            : Component.translatable("message.chonk_recipes.filter_copier.copied", count, typeName);
        player.sendOverlayMessage(msg);
        level.playSound(null, context.getClickedPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.6F, 1.15F);
        return InteractionResult.SUCCESS;
    }

    public static SavedPipeFilters readFilters(Pipe pipe, PipeFilterType type) {
        PipeBehaviour beh = pipe.getBehaviour();
        List<ItemStack> items = new ArrayList<>();
        int slotsPerSide;
        int mode = -1;
        List<Integer> emzuliColours = List.of();

        switch (type) {
            case DIAMOND_ITEM, DIAMOND_FLUID -> {
                ExpandedDiamondPipe dia = (ExpandedDiamondPipe) (PipeBehaviourDiamond) beh;
                slotsPerSide = dia.chonkRecipes$getFiltersPerSide();
                for (int side = 0; side < ExpandedDiamondPipe.SIDE_COUNT; side++) {
                    for (int col = 0; col < slotsPerSide; col++) {
                        items.add(dia.chonkRecipes$getFilter(side, col).copy());
                    }
                }
            }
            case WOOD_DIAMOND_ITEM, WOOD_DIAMOND_FLUID -> {
                PipeBehaviourWoodDiamond wd = (PipeBehaviourWoodDiamond) beh;
                slotsPerSide = wd.filters.getSlots();
                mode = wd.filterMode.ordinal();
                for (int i = 0; i < slotsPerSide; i++) {
                    items.add(wd.filters.getStackInSlot(i).copy());
                }
            }
            case ENGINEERED_DIAMOND_ITEM, ENGINEERED_DIAMOND_FLUID -> {
                PipeBehaviourEngineeredDiamondWood ed = (PipeBehaviourEngineeredDiamondWood) beh;
                slotsPerSide = ed.filters.getSlots();
                mode = ed.filterMode.ordinal();
                for (int i = 0; i < slotsPerSide; i++) {
                    items.add(ed.filters.getStackInSlot(i).copy());
                }
            }
            case EMZULI -> {
                PipeBehaviourEmzuli em = (PipeBehaviourEmzuli) beh;
                slotsPerSide = em.invFilters.getSlots();
                for (int i = 0; i < slotsPerSide; i++) {
                    items.add(em.invFilters.getStackInSlot(i).copy());
                }
                List<Integer> colours = new ArrayList<>(PipeBehaviourEmzuli.SlotIndex.VALUES.length);
                for (PipeBehaviourEmzuli.SlotIndex idx : PipeBehaviourEmzuli.SlotIndex.VALUES) {
                    DyeColor c = em.slotColours.get(idx);
                    colours.add(c == null ? -1 : c.getId());
                }
                emzuliColours = colours;
            }
            case OBSIDIAN_DIAMOND -> {
                PipeBehaviourObsidianDiamond od = (PipeBehaviourObsidianDiamond) beh;
                slotsPerSide = od.filters.getSlots();
                for (int i = 0; i < slotsPerSide; i++) {
                    items.add(od.filters.getStackInSlot(i).copy());
                }
            }
            default -> throw new IllegalStateException("Unsupported type: " + type);
        }
        return new SavedPipeFilters(type.id, slotsPerSide, mode, items, emzuliColours);
    }

    private static InteractionResult pasteToPipe(ItemStack stack, TilePipeHolder holder, Pipe pipe, Player player, Level level, UseOnContext context) {
        SavedPipeFilters saved = stack.get(PipeUtilities.SAVED_PIPE_FILTERS.get());
        if (saved == null || saved.pipeType() == null) {
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_copier.empty"));
            return InteractionResult.SUCCESS;
        }
        PipeFilterType savedType = saved.pipeType();
        PipeFilterType targetType = detectType(pipe);
        if (!compatible(savedType, targetType)) {
            player.sendOverlayMessage(
                Component.translatable("message.chonk_recipes.filter_copier.incompatible", Component.translatable(savedType.translationKey))
            );
            return InteractionResult.SUCCESS;
        }

        int capacity = targetCapacity(pipe, targetType);
        int needed = saved.nonEmptyCount();
        if (capacity > 0 && needed > capacity) {
            player.sendOverlayMessage(Component.translatable("message.chonk_recipes.filter_copier.too_many", needed, capacity));
            return InteractionResult.SUCCESS;
        }

        PasteResult result = applyFilters(pipe, targetType, saved);
        holder.setChanged();
        holder.scheduleNetworkUpdate(PipeMessageReceiver.BEHAVIOUR);
        holder.scheduleNetworkGuiUpdate(PipeMessageReceiver.BEHAVIOUR);
        level.playSound(null, context.getClickedPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.6F, 0.95F);

        Component msg;
        if (result.dropped > 0) {
            msg = Component.translatable("message.chonk_recipes.filter_copier.pasted_truncated", result.pasted, result.dropped);
        } else if (result.pasted == 1) {
            msg = Component.translatable("message.chonk_recipes.filter_copier.pasted_one");
        } else {
            msg = Component.translatable("message.chonk_recipes.filter_copier.pasted", result.pasted);
        }
        player.sendOverlayMessage(msg);
        return InteractionResult.SUCCESS;
    }

    public record PasteResult(int pasted, int dropped) {}

    /** Slots in a Diamond Wooden Extraction Pipe or Engineered Diamond Wooden Pipe; 0 for other pipes. */
    private static int targetCapacity(Pipe pipe, PipeFilterType type) {
        return switch (type) {
            case WOOD_DIAMOND_ITEM, WOOD_DIAMOND_FLUID -> ((PipeBehaviourWoodDiamond) pipe.getBehaviour()).filters.getSlots();
            case ENGINEERED_DIAMOND_ITEM, ENGINEERED_DIAMOND_FLUID -> ((PipeBehaviourEngineeredDiamondWood) pipe.getBehaviour()).filters.getSlots();
            default -> 0;
        };
    }

    private static List<ItemStack> compact(List<ItemStack> src) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : src) {
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * Saved filters paste into a pipe of the same type, and also between BuildCraft's Diamond Wooden
     * Extraction Pipe and the Engineered Diamond Wooden Pipe of the same kind (item or fluid): both
     * keep one flat list of ghost filters and the same four modes.
     */
    public static boolean compatible(PipeFilterType saved, PipeFilterType target) {
        if (saved == target) {
            return true;
        }
        return (saved == PipeFilterType.WOOD_DIAMOND_ITEM && target == PipeFilterType.ENGINEERED_DIAMOND_ITEM)
            || (saved == PipeFilterType.ENGINEERED_DIAMOND_ITEM && target == PipeFilterType.WOOD_DIAMOND_ITEM)
            || (saved == PipeFilterType.WOOD_DIAMOND_FLUID && target == PipeFilterType.ENGINEERED_DIAMOND_FLUID)
            || (saved == PipeFilterType.ENGINEERED_DIAMOND_FLUID && target == PipeFilterType.WOOD_DIAMOND_FLUID);
    }

    public static PasteResult applyFilters(Pipe pipe, PipeFilterType type, SavedPipeFilters saved) {
        PipeBehaviour beh = pipe.getBehaviour();
        int pasted = 0;
        int dropped = 0;

        switch (type) {
            case DIAMOND_ITEM, DIAMOND_FLUID -> {
                ExpandedDiamondPipe dst = (ExpandedDiamondPipe) (PipeBehaviourDiamond) beh;
                int srcPerSide = Math.max(1, saved.slotsPerSide());
                int dstPerSide = dst.chonkRecipes$getFiltersPerSide();
                List<ItemStack> src = saved.filters();
                for (int side = 0; side < ExpandedDiamondPipe.SIDE_COUNT; side++) {
                    for (int col = 0; col < dstPerSide; col++) {
                        int srcIdx = side * srcPerSide + col;
                        ItemStack s = (col < srcPerSide && srcIdx < src.size()) ? src.get(srcIdx).copy() : ItemStack.EMPTY;
                        dst.chonkRecipes$setFilter(side, col, s);
                        if (!s.isEmpty()) {
                            pasted++;
                        }
                    }
                    for (int col = dstPerSide; col < srcPerSide; col++) {
                        int srcIdx = side * srcPerSide + col;
                        if (srcIdx < src.size() && !src.get(srcIdx).isEmpty()) {
                            dropped++;
                        }
                    }
                }
            }
            case WOOD_DIAMOND_ITEM, WOOD_DIAMOND_FLUID -> {
                PipeBehaviourWoodDiamond wd = (PipeBehaviourWoodDiamond) beh;
                List<ItemStack> src = saved.filters();
                // A saved filter with more slots than this pipe (Engineered Diamond Wooden, 18) is
                // compacted in order; pasteToPipe refuses it first if it holds more filters than fit.
                List<ItemStack> fit = src.size() > wd.filters.getSlots() ? compact(src) : src;
                for (int i = 0; i < wd.filters.getSlots(); i++) {
                    ItemStack s = i < fit.size() ? fit.get(i).copy() : ItemStack.EMPTY;
                    wd.filters.setStackInSlot(i, s);
                    if (!s.isEmpty()) {
                        pasted++;
                    }
                }
                if (saved.filterMode() >= 0) {
                    PipeBehaviourWoodDiamond.FilterMode[] modes = PipeBehaviourWoodDiamond.FilterMode.values();
                    wd.filterMode = modes[Math.min(saved.filterMode(), modes.length - 1)];
                }
                wd.currentFilter = 0;
            }
            case ENGINEERED_DIAMOND_ITEM, ENGINEERED_DIAMOND_FLUID -> {
                PipeBehaviourEngineeredDiamondWood ed = (PipeBehaviourEngineeredDiamondWood) beh;
                List<ItemStack> src = saved.filters();
                for (int i = 0; i < ed.filters.getSlots(); i++) {
                    ItemStack s = i < src.size() ? src.get(i).copy() : ItemStack.EMPTY;
                    ed.filters.setStackInSlot(i, s);
                    if (!s.isEmpty()) {
                        pasted++;
                    }
                }
                if (saved.filterMode() >= 0) {
                    ed.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.get(saved.filterMode());
                }
                ed.currentFilter = 0;
            }
            case EMZULI -> {
                PipeBehaviourEmzuli em = (PipeBehaviourEmzuli) beh;
                List<ItemStack> src = saved.filters();
                for (int i = 0; i < em.invFilters.getSlots(); i++) {
                    ItemStack s = i < src.size() ? src.get(i).copy() : ItemStack.EMPTY;
                    em.invFilters.setStackInSlot(i, s);
                    if (!s.isEmpty()) {
                        pasted++;
                    }
                }
                List<Integer> colours = saved.emzuliColours();
                PipeBehaviourEmzuli.SlotIndex[] indices = PipeBehaviourEmzuli.SlotIndex.VALUES;
                for (int i = 0; i < indices.length; i++) {
                    int id = i < colours.size() ? colours.get(i) : -1;
                    if (id >= 0) {
                        em.slotColours.put(indices[i], DyeColor.byId(id));
                    } else {
                        em.slotColours.remove(indices[i]);
                    }
                }
            }
            case OBSIDIAN_DIAMOND -> {
                PipeBehaviourObsidianDiamond od = (PipeBehaviourObsidianDiamond) beh;
                List<ItemStack> src = saved.filters();
                for (int i = 0; i < od.filters.getSlots(); i++) {
                    ItemStack s = i < src.size() ? src.get(i).copy() : ItemStack.EMPTY;
                    od.filters.setStackInSlot(i, s);
                    if (!s.isEmpty()) {
                        pasted++;
                    }
                }
            }
        }
        return new PasteResult(pasted, dropped);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable("item.chonk_recipes.filter_copier.tooltip").withStyle(ChatFormatting.GRAY));
        SavedPipeFilters saved = stack.get(PipeUtilities.SAVED_PIPE_FILTERS.get());
        if (saved == null || saved.pipeType() == null) {
            tooltip.accept(Component.translatable("item.chonk_recipes.filter_copier.tooltip.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        Component typeName = Component.translatable(saved.pipeType().translationKey);
        int count = saved.nonEmptyCount();
        Component summary = count == 1
            ? Component.translatable("item.chonk_recipes.filter_copier.tooltip.saved_one", typeName)
            : Component.translatable("item.chonk_recipes.filter_copier.tooltip.saved", typeName, count);
        tooltip.accept(summary.copy().withStyle(ChatFormatting.AQUA));
        if (saved.filterMode() >= 0) {
            String modeKey = switch (saved.filterMode()) {
                case 1 -> "filter_copier.chonk_recipes.mode.blacklist";
                case 2 -> "filter_copier.chonk_recipes.mode.round_robin";
                case 3 -> "filter_copier.chonk_recipes.mode.round_robin_blocking";
                default -> "filter_copier.chonk_recipes.mode.whitelist";
            };
            tooltip.accept(Component.translatable("item.chonk_recipes.filter_copier.tooltip.mode", Component.translatable(modeKey)).withStyle(ChatFormatting.YELLOW));
        }
    }
}
