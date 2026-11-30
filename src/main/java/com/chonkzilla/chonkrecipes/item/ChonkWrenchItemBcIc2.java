package com.chonkzilla.chonkrecipes.item;

import me.kenny.ic2r.api.item.IEnhancedOverlayProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Combined BuildCraft + IC2 subclass: keeps {@code IToolWrench} from
 * {@link ChonkWrenchItemBc} and adds {@link IEnhancedOverlayProvider} so the
 * IC2 face/rotation grid overlay also draws. Loaded only when both mods are present.
 */
public class ChonkWrenchItemBcIc2 extends ChonkWrenchItemBc implements IEnhancedOverlayProvider {
    public ChonkWrenchItemBcIc2(Properties properties) {
        super(properties);
    }

    public static ChonkWrenchItem create(Properties properties) {
        return new ChonkWrenchItemBcIc2(properties);
    }

    @Override
    public boolean providesEnhancedOverlay(Level level, BlockPos pos, Direction side, Player player, ItemStack stack) {
        return ChonkWrenchIc2.isWrenchTarget(level.getBlockState(pos));
    }
}
