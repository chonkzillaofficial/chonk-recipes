package com.chonkzilla.chonkrecipes.mixin.bcce;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondContainer;
import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;

import buildcraft.lib.gui.ContainerPipe;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.tile.item.IItemHandlerAdv;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.container.ContainerDiamondPipe;
import buildcraft.transport.internal.pipe.IPipeHolder;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

@Mixin(value = ContainerDiamondPipe.class, remap = false)
public abstract class ContainerDiamondPipeMixin extends ContainerPipe implements ExpandedDiamondContainer {
    @Shadow
    @Final
    private PipeBehaviourDiamond behaviour;

    @Shadow
    @Final
    public IItemHandlerAdv filters;

    @Unique
    private static final int EXPANDED_PLAYER_INV_X_OFFSET = 36;

    protected ContainerDiamondPipeMixin(Inventory playerInventory, MenuType<?> type, int syncId, IPipeHolder pipeHolder) {
        super(playerInventory, type, syncId, pipeHolder);
    }

    @Override
    public boolean chonkRecipes$isExpanded() {
        return this.behaviour != null && ((ExpandedDiamondPipe) this.behaviour).chonkRecipes$isExpanded();
    }

    @Inject(method = "lambda$create$0", at = @At("HEAD"), cancellable = true)
    private static void chonkRecipes$createExpandedClientContainer(
        int syncId,
        Inventory playerInv,
        Level level,
        BlockPos pos,
        CallbackInfoReturnable<ContainerDiamondPipe> cir
    ) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof IPipeHolder holder
            && holder.getPipe() != Pipe.EMPTY
            && holder.getPipe().getBehaviour() instanceof PipeBehaviourDiamond diamond
            && ((ExpandedDiamondPipe) diamond).chonkRecipes$isExpanded()) {
            cir.setReturnValue(new ContainerDiamondPipe(
                syncId,
                playerInv,
                new ItemHandlerSimple(ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED),
                diamond
            ));
        }
    }

    @Redirect(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lbuildcraft/lib/tile/item/IItemHandlerAdv;Lbuildcraft/transport/pipe/behaviour/PipeBehaviourDiamond;)V",
        at = @At(value = "INVOKE", target = "Lbuildcraft/transport/container/ContainerDiamondPipe;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;")
    )
    private Slot chonkRecipes$skipDefaultSlotsWhenExpanded(ContainerDiamondPipe self, Slot slot) {
        if (this.chonkRecipes$isExpanded()) {
            return slot;
        }
        return this.addSlot(slot);
    }

    @Inject(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lbuildcraft/lib/tile/item/IItemHandlerAdv;Lbuildcraft/transport/pipe/behaviour/PipeBehaviourDiamond;)V",
        at = @At("TAIL")
    )
    private void chonkRecipes$addExpandedSlots(
        int syncId,
        Inventory playerInventory,
        IItemHandlerAdv filters,
        PipeBehaviourDiamond behaviour,
        CallbackInfo ci
    ) {
        if (!this.chonkRecipes$isExpanded()) {
            return;
        }
        for (int row = 0; row < ExpandedDiamondPipe.SIDE_COUNT; row++) {
            for (int col = 0; col < ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED; col++) {
                this.addSlot(new SlotPhantom(
                    filters,
                    row * ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED + col,
                    8 + col * 18,
                    18 + row * 18
                ));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(
                    playerInventory,
                    col + row * 9 + 9,
                    8 + EXPANDED_PLAYER_INV_X_OFFSET + col * 18,
                    140 + row * 18
                ));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(
                playerInventory,
                col,
                8 + EXPANDED_PLAYER_INV_X_OFFSET + col * 18,
                198
            ));
        }
    }
}
