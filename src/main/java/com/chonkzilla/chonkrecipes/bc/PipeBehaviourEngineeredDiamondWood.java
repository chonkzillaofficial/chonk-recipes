package com.chonkzilla.chonkrecipes.bc;

import java.io.IOException;

import buildcraft.lib.compat.NbtCompat;
import buildcraft.lib.internal.core.IStackFilter;
import buildcraft.lib.inventory.filter.ArrayFluidFilter;
import buildcraft.lib.inventory.filter.DelegatingItemHandlerFilter;
import buildcraft.lib.inventory.filter.InvertedFluidFilter;
import buildcraft.lib.inventory.filter.InvertedStackFilter;
import buildcraft.lib.misc.InteractionResultHolder;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.net.BCNetworkSide;
import buildcraft.lib.net.BCPacketContext;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.internal.pipe.IFlowFluid;
import buildcraft.transport.internal.pipe.IFlowItems;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.IPipeHolder.PipeMessageReceiver;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * Engineered Diamond Wooden Pipe: the Engineered Wooden Extraction Pipe (same built-in redstone
 * engines, same Extraction ON/OFF switch, same housing and extraction-side ring) plus the filter of
 * BuildCraft's diamond wooden pipe with twice the slots: 18 ghost filters in two rows of 9 and the
 * same four modes (whitelist, blacklist, round robin skipping, round robin blocking), behaving as
 * BuildCraft CE 8.0.33's diamond wooden pipe does.
 */
public class PipeBehaviourEngineeredDiamondWood extends PipeBehaviourEngineeredWood {
    public static final int FILTER_SLOTS = 18;

    public enum FilterMode {
        WHITE_LIST,
        BLACK_LIST,
        ROUND_ROBIN,
        ROUND_ROBIN_BLOCKING;

        public static FilterMode get(int index) {
            return switch (index) {
                case 1 -> BLACK_LIST;
                case 2 -> ROUND_ROBIN;
                case 3 -> ROUND_ROBIN_BLOCKING;
                default -> WHITE_LIST;
            };
        }

        public boolean usesRoundRobinCursor() {
            return this == ROUND_ROBIN || this == ROUND_ROBIN_BLOCKING;
        }
    }

    public final ItemHandlerSimple filters = new ItemHandlerSimple(FILTER_SLOTS, this::onSlotChanged);
    public FilterMode filterMode = FilterMode.WHITE_LIST;
    public int currentFilter = 0;
    public boolean filterValid = false;

    public PipeBehaviourEngineeredDiamondWood(IPipe pipe) {
        super(pipe);
    }

    public PipeBehaviourEngineeredDiamondWood(IPipe pipe, CompoundTag nbt) {
        super(pipe, nbt);
        this.filters.deserializeNBT(TilePipeHolder.getRegistryAccess(pipe), NbtCompat.getCompound(nbt, "filters"));
        this.filterMode = FilterMode.get(NbtCompat.getByte(nbt, "mode"));
        this.currentFilter = NbtCompat.getByte(nbt, "currentFilter") % FILTER_SLOTS;
        this.filterValid = hasAnyFilter();
    }

    @Override
    public CompoundTag writeToNbt() {
        CompoundTag nbt = super.writeToNbt();
        nbt.put("filters", this.filters.serializeNBT(TilePipeHolder.getRegistryAccess(this.pipe)));
        nbt.putByte("mode", (byte) this.filterMode.ordinal());
        nbt.putByte("currentFilter", (byte) this.currentFilter);
        return nbt;
    }

    @Override
    public void writePayload(FriendlyByteBuf buffer, BCNetworkSide side) {
        super.writePayload(buffer, side);
        if (side == BCNetworkSide.SERVER) {
            buffer.writeByte(this.filterMode.ordinal());
            buffer.writeByte(this.currentFilter);
            buffer.writeBoolean(this.filterValid);
        }
    }

    @Override
    public void readPayload(FriendlyByteBuf buffer, BCNetworkSide side, BCPacketContext ctx) throws IOException {
        super.readPayload(buffer, side, ctx);
        if (side == BCNetworkSide.CLIENT) {
            this.filterMode = FilterMode.get(buffer.readUnsignedByte());
            this.currentFilter = buffer.readUnsignedByte() % FILTER_SLOTS;
            this.filterValid = buffer.readBoolean();
        }
    }

    private boolean hasAnyFilter() {
        for (int i = 0; i < FILTER_SLOTS; i++) {
            if (!this.filters.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void onSlotChanged(Object itemHandler, int slot, ItemStack before, ItemStack after) {
        if (!after.isEmpty()) {
            if (!this.filterValid) {
                this.currentFilter = slot;
                this.filterValid = true;
            }
        } else if (slot == this.currentFilter) {
            advanceFilter();
        }
        this.pipe.getHolder().getPipeTile().setChanged();
    }

    public void setFilterMode(FilterMode mode) {
        if (this.filterMode != mode) {
            this.filterMode = mode;
            this.pipe.getHolder().getPipeTile().setChanged();
            this.pipe.getHolder().scheduleNetworkUpdate(PipeMessageReceiver.BEHAVIOUR);
        }
    }

    private IStackFilter getStackFilter() {
        switch (this.filterMode) {
            case BLACK_LIST:
                return new InvertedStackFilter(new DelegatingItemHandlerFilter(StackUtil::isMatchingItemOrList, this.filters));
            case ROUND_ROBIN:
            case ROUND_ROBIN_BLOCKING:
                return comparison -> StackUtil.isMatchingItemOrList(this.filters.getStackInSlot(this.currentFilter), comparison);
            case WHITE_LIST:
            default:
                if (!hasAnyFilter()) {
                    return s -> true;
                }
                return new DelegatingItemHandlerFilter(StackUtil::isMatchingItemOrList, this.filters);
        }
    }

    @Override
    protected int extractItems(IFlowItems flow, Direction dir, int count, FluidAction simulate) {
        if (!this.filterMode.usesRoundRobinCursor()) {
            if (this.filters.getStackInSlot(this.currentFilter).isEmpty()) {
                advanceFilter();
            }
            return flow.tryExtractItems(1, getCurrentDir(), null, getStackFilter(), simulate);
        }

        if (this.filters.getStackInSlot(this.currentFilter).isEmpty()) {
            advanceFilter();
        }
        if (!this.filterValid) {
            return 0;
        }

        if (this.filterMode == FilterMode.ROUND_ROBIN_BLOCKING) {
            ItemStack filter = this.filters.getStackInSlot(this.currentFilter);
            int extracted = flow.tryExtractItems(1, getCurrentDir(), null,
                comparison -> StackUtil.isMatchingItemOrList(filter, comparison), simulate);
            if (extracted > 0 && simulate.execute()) {
                advanceFilter();
            }
            return extracted;
        }

        for (int offset = 0; offset < FILTER_SLOTS; offset++) {
            int filterIndex = (this.currentFilter + offset) % FILTER_SLOTS;
            ItemStack filter = this.filters.getStackInSlot(filterIndex);
            if (filter.isEmpty()) {
                continue;
            }
            int extracted = flow.tryExtractItems(1, getCurrentDir(), null,
                comparison -> StackUtil.isMatchingItemOrList(filter, comparison), simulate);
            if (extracted > 0) {
                if (simulate.execute()) {
                    this.currentFilter = filterIndex;
                    this.filterValid = true;
                    advanceFilter();
                }
                return extracted;
            }
        }
        return 0;
    }

    @Override
    protected FluidStack extractFluid(IFlowFluid flow, Direction dir, int millibuckets, FluidAction simulate) {
        if (!this.filterMode.usesRoundRobinCursor() && this.filters.getStackInSlot(this.currentFilter).isEmpty()) {
            advanceFilter();
        }

        ArrayFluidFilter fluidFilter = new ArrayFluidFilter(this.filters.stacks);
        switch (this.filterMode) {
            case BLACK_LIST:
                if (!fluidFilter.hasFilter()) {
                    return flow.tryExtractFluid(millibuckets, dir, FluidStack.EMPTY, simulate);
                }
                FluidStack blacklisted = flow.tryExtractFluidAdv(millibuckets, dir, new InvertedFluidFilter(fluidFilter), simulate).getObject();
                return blacklisted == null ? FluidStack.EMPTY : blacklisted;
            case ROUND_ROBIN:
                for (int offset = 0; offset < FILTER_SLOTS; offset++) {
                    int filterIndex = (this.currentFilter + offset) % FILTER_SLOTS;
                    ItemStack stack = this.filters.getStackInSlot(filterIndex);
                    FluidStack target = stack.isEmpty() ? FluidStack.EMPTY : FluidUtil.getFirstStackContained(stack);
                    if (target.isEmpty()) {
                        continue;
                    }
                    FluidStack extracted = flow.tryExtractFluid(millibuckets, dir, target, simulate);
                    if (extracted != null && !extracted.isEmpty() && extracted.getAmount() > 0) {
                        if (simulate.execute()) {
                            this.currentFilter = filterIndex;
                            this.filterValid = true;
                            advanceFluidFilter();
                        }
                        return extracted;
                    }
                }
                return FluidStack.EMPTY;
            // BuildCraft CE 8.0.33's fluid switch has no round robin (blocking) case, so that mode
            // extracts like the whitelist there; same here.
            case ROUND_ROBIN_BLOCKING:
            case WHITE_LIST:
            default:
                if (!fluidFilter.hasFilter()) {
                    return flow.tryExtractFluid(millibuckets, dir, FluidStack.EMPTY, simulate);
                }
                InteractionResultHolder<FluidStack> result = flow.tryExtractFluidAdv(millibuckets, dir, fluidFilter, simulate);
                FluidStack extracted = result.getObject();
                if (result.getResult() != InteractionResult.PASS) {
                    return extracted == null ? FluidStack.EMPTY : extracted;
                }
                for (int i = 0; i < FILTER_SLOTS; i++) {
                    ItemStack stack = this.filters.getStackInSlot(i);
                    if (stack.isEmpty()) {
                        continue;
                    }
                    FluidStack target = FluidUtil.getFirstStackContained(stack);
                    if (target.isEmpty() || target.getAmount() <= 0) {
                        continue;
                    }
                    extracted = flow.tryExtractFluid(millibuckets, dir, target, simulate);
                    if (extracted != null && !extracted.isEmpty() && extracted.getAmount() > 0) {
                        return extracted;
                    }
                }
                return FluidStack.EMPTY;
        }
    }

    private void advanceFluidFilter() {
        int lastFilter = this.currentFilter;
        this.filterValid = false;
        do {
            this.currentFilter = (this.currentFilter + 1) % FILTER_SLOTS;
            ItemStack candidate = this.filters.getStackInSlot(this.currentFilter);
            if (!candidate.isEmpty() && !FluidUtil.getFirstStackContained(candidate).isEmpty()) {
                this.filterValid = true;
                break;
            }
        } while (this.currentFilter != lastFilter);
        if (lastFilter != this.currentFilter) {
            this.pipe.getHolder().scheduleNetworkGuiUpdate(PipeMessageReceiver.BEHAVIOUR);
        }
    }

    private void advanceFilter() {
        int lastFilter = this.currentFilter;
        this.filterValid = false;
        while (true) {
            this.currentFilter++;
            if (this.currentFilter >= FILTER_SLOTS) {
                this.currentFilter = 0;
            }
            if (!this.filters.getStackInSlot(this.currentFilter).isEmpty()) {
                this.filterValid = true;
                break;
            }
            if (this.currentFilter == lastFilter) {
                break;
            }
        }
        if (lastFilter != this.currentFilter) {
            this.pipe.getHolder().scheduleNetworkGuiUpdate(PipeMessageReceiver.BEHAVIOUR);
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EngineeredDiamondPipeMenu(id, inventory, this);
    }
}
