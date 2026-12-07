package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.compat.NbtCompat;
import buildcraft.lib.internal.core.EnumPipePart;
import buildcraft.lib.internal.core.IStackFilter;
import buildcraft.lib.internal.inventory.IItemTransactor;
import buildcraft.lib.inventory.ItemTransactorHelper;
import buildcraft.lib.misc.EntityUtil;
import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.internal.IItemPluggable;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.internal.pipe.IFlowItems;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.PipeFlow;
import buildcraft.transport.pipe.behaviour.PipeBehaviourObsidian;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Obsidian Diamond Pipe: a normal BuildCraft obsidian pipe (same range, same engine and touch
 * pickup rules) with a 9-slot ghost filter, whitelist or blacklist, matched like a diamond pipe
 * (item type, NBT ignored). Anything the filter rejects is simply never touched: it stays on the
 * ground and costs no power. An empty filter picks up everything.
 */
public class PipeBehaviourObsidianDiamond extends PipeBehaviourObsidian implements MenuProvider {
    public static final int FILTER_SLOTS = 9;

    public enum FilterMode {
        WHITE_LIST,
        BLACK_LIST;

        public static FilterMode get(int index) {
            return index == 1 ? BLACK_LIST : WHITE_LIST;
        }
    }

    public final ItemHandlerSimple filters = new ItemHandlerSimple(FILTER_SLOTS, this::onFilterSlotChange);
    public FilterMode filterMode = FilterMode.WHITE_LIST;

    public PipeBehaviourObsidianDiamond(IPipe pipe) {
        super(pipe);
    }

    public PipeBehaviourObsidianDiamond(IPipe pipe, CompoundTag nbt) {
        super(pipe, nbt);
        this.filters.deserializeNBT(TilePipeHolder.getRegistryAccess(pipe), NbtCompat.getCompound(nbt, "filters"));
        this.filterMode = FilterMode.get(NbtCompat.getByte(nbt, "mode"));
    }

    @Override
    public CompoundTag writeToNbt() {
        CompoundTag nbt = super.writeToNbt();
        nbt.put("filters", this.filters.serializeNBT(TilePipeHolder.getRegistryAccess(this.pipe)));
        nbt.putByte("mode", (byte) this.filterMode.ordinal());
        return nbt;
    }

    private void onFilterSlotChange(Object itemHandler, int slot, ItemStack before, ItemStack after) {
        markDirty();
    }

    public void setFilterMode(FilterMode mode) {
        if (this.filterMode != mode) {
            this.filterMode = mode;
            markDirty();
        }
    }

    private void markDirty() {
        if (this.pipe != null && this.pipe.getHolder() != null && this.pipe.getHolder().getPipeTile() != null) {
            this.pipe.getHolder().getPipeTile().setChanged();
        }
    }

    /** True when at least one ghost slot is filled; an empty filter means "pick up everything". */
    public boolean hasFilter() {
        for (int i = 0; i < this.filters.getSlots(); i++) {
            if (!this.filters.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Same matching rule as BuildCraft diamond pipes: item type (plus damage), NBT ignored, item lists supported. */
    public boolean allows(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (!hasFilter()) {
            return true;
        }
        boolean listed = false;
        for (int i = 0; i < this.filters.getSlots(); i++) {
            ItemStack filter = this.filters.getStackInSlot(i);
            if (!filter.isEmpty() && StackUtil.isMatchingItemOrList(filter, stack)) {
                listed = true;
                break;
            }
        }
        return this.filterMode == FilterMode.WHITE_LIST ? listed : !listed;
    }

    @Override
    protected long trySuckEntity(Entity entity, Direction faceFrom, long power, FluidAction simulate) {
        if (!hasFilter()) {
            return super.trySuckEntity(entity, faceFrom, power, simulate);
        }
        if (entity instanceof ItemEntity itemEntity) {
            // Rejected items are left alone: no pickup, no power spent.
            if (!allows(itemEntity.getItem())) {
                return power;
            }
            return super.trySuckEntity(entity, faceFrom, power, simulate);
        }
        return trySuckFiltered(entity, faceFrom, power, simulate);
    }

    /** Non-item entities that hold items (chest minecarts, arrows, ...): same maths as vanilla, filtered extract. */
    private long trySuckFiltered(Entity entity, Direction faceFrom, long power, FluidAction simulate) {
        if (entity.isRemoved() || entity instanceof LivingEntity) {
            return power;
        }
        PipeFlow flow = this.pipe.getFlow();
        if (!(flow instanceof IFlowItems flowItem)) {
            return power;
        }
        IItemTransactor transactor = ItemTransactorHelper.getTransactorForEntity(entity, faceFrom.getOpposite());
        long powerReqPerItem;
        int max;
        if (power == Long.MAX_VALUE) {
            max = Integer.MAX_VALUE;
            powerReqPerItem = 0L;
        } else {
            double distance = Math.sqrt(entity.getOnPos().distSqr(this.pipe.getHolder().getPipePos()));
            powerReqPerItem = (long) (Math.max(1.0, distance) * 250000.0 + 500000.0);
            max = (int) (power / powerReqPerItem);
        }
        IStackFilter filter = this::allows;
        ItemStack extracted = transactor.extract(filter, 1, max, simulate.simulate());
        if (extracted.isEmpty()) {
            return power;
        }
        if (simulate.execute()) {
            flowItem.insertItemsForce(extracted, faceFrom, null, 0.04);
        }
        return power - powerReqPerItem * extracted.getCount();
    }

    @Override
    public boolean onPipeActivate(Player player, BlockHitResult trace, Level level, EnumPipePart part) {
        if (EntityUtil.getWrenchHand(player) != null) {
            return super.onPipeActivate(player, trace, level, part);
        }
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!held.isEmpty() && held.getItem() instanceof IItemPluggable) {
            return false;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(this, buffer -> buffer.writeBlockPos(this.pipe.getHolder().getPipePos()));
        }
        return true;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ObsidianDiamondMenu(id, inventory, this.filters, this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(this.pipe.getDefinition().identifier.toLanguageKey("pipe"));
    }
}
