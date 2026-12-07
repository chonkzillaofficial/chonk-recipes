package com.chonkzilla.chonkrecipes.block;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Stairs whose blast resistance comes from their own properties instead of the (vanilla) base block's. */
public class ReinforcedStairBlock extends StairBlock {
    public ReinforcedStairBlock(BlockState baseState, BlockBehaviour.Properties properties) {
        super(baseState, properties);
    }

    @Override
    public float getExplosionResistance() {
        return this.explosionResistance;
    }
}
