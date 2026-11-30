package com.chonkzilla.chonkrecipes.block;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jspecify.annotations.Nullable;

/**
 * Water-only tank that fills from rain. External handlers may only drain.
 */
public class RainCollectorBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 4000;
    /** Regular rain: 1000 mB per 1200 ticks (1 minute). */
    public static final int RAIN_MB = 1000;
    public static final int RAIN_TICKS = 1200;
    /** Thunderstorm: 1000 mB per 300 ticks (15 seconds). */
    public static final int THUNDER_MB = 1000;
    public static final int THUNDER_TICKS = 300;
    /** Common remainder unit: LCM of the two periods. */
    private static final int RATE_DENOMINATOR = 1200;

    private final Tank tank = new Tank();
    /** Fractional mB accumulator in 1/1200 mB units. */
    private int remainder;

    public RainCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(ChonkRecipes.RAIN_COLLECTOR_BE.get(), pos, state);
    }

    public FluidStacksResourceHandler getFluidHandler() {
        return tank;
    }

    public int getFluidAmount() {
        return tank.getAmountAsInt(0);
    }

    public int getComparatorOutput() {
        int amount = getFluidAmount();
        if (amount <= 0) {
            return 0;
        }
        return 1 + (amount * 14 / CAPACITY_MB);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RainCollectorBlockEntity collector) {
        collector.collectRain(level, pos);
    }

    /**
     * Collects only while it is raining (or thundering) at the block's open top
     * with sky exposure in a rainy biome. {@link Level#isRainingAt} already
     * checks rain, sky, the motion-blocking heightmap, and biome precipitation
     * (deserts and snow biomes do not count as rain).
     */
    private void collectRain(Level level, BlockPos pos) {
        if (!level.isRainingAt(pos.above())) {
            return;
        }
        int increment = level.isThundering()
            ? THUNDER_MB * RATE_DENOMINATOR / THUNDER_TICKS
            : RAIN_MB * RATE_DENOMINATOR / RAIN_TICKS;
        remainder += increment;
        int add = remainder / RATE_DENOMINATOR;
        remainder %= RATE_DENOMINATOR;
        if (add <= 0) {
            return;
        }
        int current = tank.getAmountAsInt(0);
        int space = CAPACITY_MB - current;
        if (space <= 0) {
            remainder = 0;
            return;
        }
        int filled = Math.min(space, add);
        tank.set(0, FluidResource.of(Fluids.WATER), current + filled);
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            int visual = RainCollectorBlock.visualLevel(getFluidAmount());
            if (state.hasProperty(RainCollectorBlock.LEVEL) && state.getValue(RainCollectorBlock.LEVEL) != visual) {
                level.setBlock(worldPosition, state.setValue(RainCollectorBlock.LEVEL, visual), Block.UPDATE_CLIENTS);
            } else {
                level.sendBlockUpdated(worldPosition, state, state, 3);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("tank"));
        output.putInt("remainder", remainder);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("tank").ifPresent(tank::deserialize);
        remainder = input.getIntOr("remainder", 0);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    private final class Tank extends FluidStacksResourceHandler {
        private Tank() {
            super(1, CAPACITY_MB);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == Fluids.WATER;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            // Drain-only to neighboring pipes, pumps, and item interactions that try to empty into the tank.
            return 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        protected void onContentsChanged(int index, net.neoforged.neoforge.fluids.FluidStack previousContents) {
            sync();
        }
    }
}
