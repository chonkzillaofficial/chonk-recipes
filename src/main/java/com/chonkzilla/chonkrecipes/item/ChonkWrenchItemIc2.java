package com.chonkzilla.chonkrecipes.item;

import me.kenny.ic2r.api.item.IEnhancedOverlayProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * IC2-only subclass that implements {@link IEnhancedOverlayProvider} so
 * {@code EventHandlerClient.onDrawBlockHighlight} draws the same face/rotation
 * grid the bronze wrench shows. Loaded only when {@code ic2r} is present.
 */
public class ChonkWrenchItemIc2 extends ChonkWrenchItem implements IEnhancedOverlayProvider {
    public ChonkWrenchItemIc2(Properties properties) {
        super(properties);
    }

    public static ChonkWrenchItem create(Properties properties) {
        return new ChonkWrenchItemIc2(properties);
    }

    @Override
    public boolean providesEnhancedOverlay(Level level, BlockPos pos, Direction side, Player player, ItemStack stack) {
        return ChonkWrenchIc2.isWrenchTarget(level.getBlockState(pos));
    }
}
