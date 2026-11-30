package com.chonkzilla.chonkrecipes.item;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * Hooks block-break so the Chonk Wrench gets IC2's lossless wrench drops.
 * Does not change the IC2 or BuildCraft wrench items themselves.
 */
public final class ChonkWrenchEvents {
    private ChonkWrenchEvents() {
    }

    public static void onBreakBlock(BreakBlockEvent event) {
        Player player = event.getPlayer();
        if (player == null || ChonkRecipes.CHONK_WRENCH == null) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        if (!tool.is(ChonkRecipes.CHONK_WRENCH.get())) {
            return;
        }
        if (!ModList.get().isLoaded("ic2r")) {
            return;
        }
        Level world = (Level) event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        if (ChonkWrenchIc2.tryRemove(world, player, pos, state)) {
            if (!player.getAbilities().instabuild) {
                tool.hurtAndBreak(1, player, InteractionHand.MAIN_HAND.asEquipmentSlot());
            }
            event.setCanceled(true);
        }
    }
}
