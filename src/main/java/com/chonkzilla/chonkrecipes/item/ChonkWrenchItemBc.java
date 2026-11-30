package com.chonkzilla.chonkrecipes.item;

import buildcraft.lib.internal.api.v2.BlockInteractionRuntime;
import buildcraft.lib.internal.tool.IToolWrench;
import buildcraft.lib.misc.SoundUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

/**
 * BuildCraft-only subclass that implements {@link IToolWrench}, so
 * {@code WrenchUtil.isWrench} recognises the item even if the common wrench
 * tag is disabled. Loaded only when {@code buildcraftlib} is present.
 */
public class ChonkWrenchItemBc extends ChonkWrenchItem implements IToolWrench {
    public ChonkWrenchItemBc(Properties properties) {
        super(properties);
    }

    public static ChonkWrenchItem create(Properties properties) {
        return new ChonkWrenchItemBc(properties);
    }

    @Override
    public boolean canWrench(Player player, InteractionHand hand, ItemStack stack, HitResult hit) {
        return true;
    }

    @Override
    public void wrenchUsed(Player player, InteractionHand hand, ItemStack stack, HitResult hit) {
        player.swing(hand, SwingAnimation.DEFAULT, true);
    }

    /**
     * Rotate BuildCraft machines (quarry, engines, IBlockWithFacing, and so on)
     * the same way {@code ItemWrench.useOn} does. FAIL is mapped to PASS so a
     * non-rotatable BC block (pipes, flood gates) can still run its own
     * wrench path.
     */
    static InteractionResult tryRotate(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        InteractionResult result = BlockInteractionRuntime.rotate(level, pos, state, side, player);
        SoundUtil.playSlideSound(level, pos, state, result);
        return result == InteractionResult.SUCCESS ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}
