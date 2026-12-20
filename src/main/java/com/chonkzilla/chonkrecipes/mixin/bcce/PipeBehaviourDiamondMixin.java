package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.io.IOException;
import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondFilterView;
import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;
import com.chonkzilla.chonkrecipes.bc.FilterExpanderGeometry;
import com.chonkzilla.chonkrecipes.bc.PipeUtilities;

import buildcraft.lib.compat.NbtCompat;
import buildcraft.lib.net.BCNetworkSide;
import buildcraft.lib.net.BCPacketContext;
import buildcraft.lib.tile.item.IItemHandlerAdv;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.container.ContainerDiamondPipe;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.IPipeHolder.PipeMessageReceiver;
import buildcraft.transport.internal.pipe.PipeBehaviour;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;

@Mixin(value = PipeBehaviourDiamond.class, remap = false)
public abstract class PipeBehaviourDiamondMixin extends PipeBehaviour implements ExpandedDiamondPipe {
    @Shadow
    @Final
    public ItemHandlerSimple filters;

    @Shadow
    protected abstract void onFilterSlotChange(Object handler, int slot, ItemStack before, ItemStack after);

    @Unique
    private boolean chonkRecipes$expanded = false;

    @Unique
    private final ItemHandlerSimple chonkRecipes$extraFilters = new ItemHandlerSimple(
        TOTAL_EXTRA_SLOTS,
        this::chonkRecipes$onExtraFilterChange
    );

    @Unique
    private ExpandedDiamondFilterView chonkRecipes$menuView;

    protected PipeBehaviourDiamondMixin(IPipe pipe) {
        super(pipe);
    }

    @Unique
    private void chonkRecipes$onExtraFilterChange(Object handler, int slot, ItemStack before, ItemStack after) {
        this.onFilterSlotChange(handler, slot, before, after);
    }

    @Inject(method = "<init>(Lbuildcraft/transport/internal/pipe/IPipe;Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void chonkRecipes$readExpandedNbt(IPipe pipe, CompoundTag nbt, CallbackInfo ci) {
        if (NbtCompat.getBoolean(nbt, "chonk_filter_expanded")) {
            this.chonkRecipes$expanded = true;
            CompoundTag extraTag = NbtCompat.getCompound(nbt, "chonk_extra_filters");
            this.chonkRecipes$extraFilters.deserializeNBT(TilePipeHolder.getRegistryAccess(pipe), extraTag);
        }
    }

    @Inject(method = "writeToNbt", at = @At("RETURN"))
    private void chonkRecipes$writeExpandedNbt(CallbackInfoReturnable<CompoundTag> cir) {
        if (this.chonkRecipes$expanded) {
            CompoundTag nbt = cir.getReturnValue();
            nbt.putBoolean("chonk_filter_expanded", true);
            nbt.put("chonk_extra_filters", this.chonkRecipes$extraFilters.serializeNBT(TilePipeHolder.getRegistryAccess(this.pipe)));
        }
    }

    @Override
    public void writePayload(FriendlyByteBuf buffer, BCNetworkSide side) {
        super.writePayload(buffer, side);
        if (side == BCNetworkSide.SERVER) {
            buffer.writeBoolean(this.chonkRecipes$expanded);
        }
    }

    @Override
    public void readPayload(FriendlyByteBuf buffer, BCNetworkSide side, BCPacketContext ctx) throws IOException {
        super.readPayload(buffer, side, ctx);
        if (side == BCNetworkSide.CLIENT) {
            boolean was = this.chonkRecipes$expanded;
            this.chonkRecipes$expanded = buffer.readBoolean();
            if (was != this.chonkRecipes$expanded && this.pipe != null && this.pipe.getHolder() != null) {
                this.pipe.getHolder().scheduleRenderUpdate();
            }
        }
    }

    @Override
    public void addDrops(NonNullList<ItemStack> toDrop, int fortune) {
        super.addDrops(toDrop, fortune);
        if (this.chonkRecipes$expanded && PipeUtilities.FILTER_EXPANDER != null) {
            toDrop.add(new ItemStack(PipeUtilities.FILTER_EXPANDER.get()));
        }
    }

    @Inject(method = "getTextureIndex", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$expandedCenterTexture(Direction side, CallbackInfoReturnable<Integer> cir) {
        if (side == null && this.chonkRecipes$expanded) {
            cir.setReturnValue(FilterExpanderGeometry.TEX_INDEX_EXPANDED_CENTER);
        }
    }

    @Inject(method = "createMenu", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$expandedCreateMenu(int syncId, Inventory inv, Player player, CallbackInfoReturnable<AbstractContainerMenu> cir) {
        if (this.chonkRecipes$expanded) {
            cir.setReturnValue(new ContainerDiamondPipe(
                syncId,
                inv,
                this.chonkRecipes$getMenuFilters(),
                (PipeBehaviourDiamond) (Object) this
            ));
        }
    }

    @Inject(method = "rotate", at = @At("TAIL"))
    private void chonkRecipes$rotateExtraFilters(Rotation axis, CallbackInfo ci) {
        if (!this.chonkRecipes$expanded) {
            return;
        }
        List<ItemStack> copy = List.copyOf(this.chonkRecipes$extraFilters.stacks);
        this.chonkRecipes$extraFilters.stacks.clear();
        for (Direction from : Direction.values()) {
            Direction to = axis.rotate(from);
            for (int col = 0; col < EXTRA_SLOTS_PER_SIDE; col++) {
                this.chonkRecipes$extraFilters.stacks.set(
                    to.ordinal() * EXTRA_SLOTS_PER_SIDE + col,
                    copy.get(from.ordinal() * EXTRA_SLOTS_PER_SIDE + col)
                );
            }
        }
    }

    @Override
    public boolean chonkRecipes$isExpanded() {
        return this.chonkRecipes$expanded;
    }

    @Override
    public boolean chonkRecipes$expand() {
        if (this.chonkRecipes$expanded) {
            return false;
        }
        this.chonkRecipes$expanded = true;
        if (this.pipe != null && this.pipe.getHolder() != null) {
            if (this.pipe.getHolder().getPipeTile() != null) {
                this.pipe.getHolder().getPipeTile().setChanged();
            }
            this.pipe.getHolder().scheduleNetworkUpdate(PipeMessageReceiver.BEHAVIOUR);
            this.pipe.getHolder().scheduleRenderUpdate();
        }
        return true;
    }

    @Override
    public int chonkRecipes$getFiltersPerSide() {
        return this.chonkRecipes$expanded ? FILTERS_PER_SIDE_EXPANDED : FILTERS_PER_SIDE_NORMAL;
    }

    @Override
    public ItemStack chonkRecipes$getFilter(int side, int col) {
        if (side < 0 || side >= SIDE_COUNT || col < 0 || col >= this.chonkRecipes$getFiltersPerSide()) {
            return ItemStack.EMPTY;
        }
        if (col < FILTERS_PER_SIDE_NORMAL) {
            return this.filters.getStackInSlot(side * FILTERS_PER_SIDE_NORMAL + col);
        }
        return this.chonkRecipes$extraFilters.getStackInSlot(side * EXTRA_SLOTS_PER_SIDE + (col - FILTERS_PER_SIDE_NORMAL));
    }

    @Override
    public void chonkRecipes$setFilter(int side, int col, ItemStack stack) {
        if (side < 0 || side >= SIDE_COUNT || col < 0 || col >= this.chonkRecipes$getFiltersPerSide()) {
            return;
        }
        if (col < FILTERS_PER_SIDE_NORMAL) {
            this.filters.setStackInSlot(side * FILTERS_PER_SIDE_NORMAL + col, stack);
        } else {
            this.chonkRecipes$extraFilters.setStackInSlot(side * EXTRA_SLOTS_PER_SIDE + (col - FILTERS_PER_SIDE_NORMAL), stack);
        }
    }

    @Override
    public IItemHandlerAdv chonkRecipes$getMenuFilters() {
        if (!this.chonkRecipes$expanded) {
            return this.filters;
        }
        if (this.chonkRecipes$menuView == null) {
            this.chonkRecipes$menuView = new ExpandedDiamondFilterView(this.filters, this.chonkRecipes$extraFilters);
        }
        return this.chonkRecipes$menuView;
    }
}
