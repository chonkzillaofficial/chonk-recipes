package com.chonkzilla.chonkrecipes.mixin.ic2r;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.item.ElectricChonkWrenchItem;

import me.kenny.ic2r.core.block.personal.IPersonalBlock;
import me.kenny.ic2r.core.block.tileentity.Ic2rTileEntityBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Personal / unbreakable IC2 blocks only accept {@code instanceof ItemToolWrench}
 * (or the electric wrench) when computing destroy progress. This adds the Chonk
 * Wrench (and the Electric Chonk Wrench, when it has enough charge) as an
 * additional accepted tool. IC2's own wrenches are unchanged.
 */
@Mixin(value = Ic2rTileEntityBlock.class, remap = false)
public abstract class Ic2rTileEntityBlockWrenchMixin {
    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$acceptChonkWrench(
        BlockState state,
        Player player,
        BlockGetter world,
        BlockPos pos,
        CallbackInfoReturnable<Float> cir
    ) {
        if (state.getDestroySpeed(world, pos) >= 0.0F) {
            return;
        }
        if (!(world.getBlockEntity(pos) instanceof IPersonalBlock)) {
            return;
        }
        if (!(world instanceof Level level)) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        boolean mechanical = ChonkRecipes.CHONK_WRENCH != null && tool.is(ChonkRecipes.CHONK_WRENCH.get());
        boolean electric = ElectricChonkWrenchItem.isElectric(tool) && ElectricChonkWrenchItem.canTakeEnergy(tool, 1.0);
        if (!mechanical && !electric) {
            return;
        }
        Ic2rTileEntityBlock self = (Ic2rTileEntityBlock) (Object) this;
        if (!self.wrenchCanRemove(level, pos, player)) {
            return;
        }
        cir.setReturnValue(player.getDestroySpeed(state) / 2.0F / 30.0F);
    }
}
