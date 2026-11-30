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
 * Hooks block-break so the Chonk Wrench and Electric Chonk Wrench get IC2's
 * lossless wrench drops. The mechanical wrench spends 1 durability; the
 * electric wrench spends 100 EU. Does not change IC2 or BuildCraft wrenches.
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
        boolean mechanical = ChonkRecipes.CHONK_WRENCH != null && tool.is(ChonkRecipes.CHONK_WRENCH.get());
        boolean electric = ElectricChonkWrenchItem.isElectric(tool);
        if (!mechanical && !electric) {
            return;
        }
        if (!ModList.get().isLoaded("ic2r")) {
            return;
        }
        if (electric && !ElectricChonkWrenchItem.canTakeEnergy(tool, 1.0)) {
            return;
        }
        Level world = (Level) event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        if (ChonkWrenchIc2.tryRemove(world, player, pos, state)) {
            if (!player.getAbilities().instabuild) {
                if (electric) {
                    ElectricChonkWrenchItem.consumeEnergy(tool, 1.0, player);
                } else {
                    tool.hurtAndBreak(1, player, InteractionHand.MAIN_HAND.asEquipmentSlot());
                }
            }
            event.setCanceled(true);
        }
    }
}
