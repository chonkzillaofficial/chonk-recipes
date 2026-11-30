package com.chonkzilla.chonkrecipes.block;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jspecify.annotations.Nullable;

/**
 * Drain-only tank that stores Sophisticated Core Experience fluid
 * ({@code sophisticatedcore:xp_still}) at 20 mB per XP point.
 */
public class ExperienceStillBlockEntity extends BlockEntity {
    public static final int CAPACITY_MB = 16000;
    public static final int MB_PER_XP = 20;
    public static final Identifier XP_STILL_ID = Identifier.parse("sophisticatedcore:xp_still");

    private final Tank tank = new Tank();

    public ExperienceStillBlockEntity(BlockPos pos, BlockState state) {
        super(ChonkRecipes.EXPERIENCE_STILL_BE.get(), pos, state);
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

    /**
     * Stores as many whole XP points as will fit. Returns the number stored;
     * any remainder must be left as orbs (never voided).
     */
    public int storeExperience(int xpPoints) {
        if (xpPoints <= 0) {
            return 0;
        }
        Fluid fluid = xpStillFluid();
        if (fluid == Fluids.EMPTY) {
            return 0;
        }
        int current = tank.getAmountAsInt(0);
        int space = CAPACITY_MB - current;
        if (space < MB_PER_XP) {
            return 0;
        }
        int canStore = Math.min(xpPoints, space / MB_PER_XP);
        if (canStore <= 0) {
            return 0;
        }
        tank.set(0, FluidResource.of(fluid), current + canStore * MB_PER_XP);
        sync();
        return canStore;
    }

    public void drainToPlayer(Player player) {
        int amount = getFluidAmount();
        int points = amount / MB_PER_XP;
        if (points <= 0) {
            return;
        }
        int remain = amount - points * MB_PER_XP;
        Fluid fluid = tank.getResource(0).getFluid();
        if (remain > 0 && fluid != Fluids.EMPTY) {
            tank.set(0, FluidResource.of(fluid), remain);
        } else {
            tank.set(0, FluidResource.EMPTY, 0);
        }
        player.giveExperiencePoints(points);
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        sync();
    }

    public static Fluid xpStillFluid() {
        return BuiltInRegistries.FLUID.get(XP_STILL_ID).map(holder -> holder.value()).orElse(Fluids.EMPTY);
    }

    void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            int visual = ExperienceStillBlock.visualLevel(getFluidAmount());
            if (state.hasProperty(ExperienceStillBlock.LEVEL) && state.getValue(ExperienceStillBlock.LEVEL) != visual) {
                level.setBlock(worldPosition, state.setValue(ExperienceStillBlock.LEVEL, visual), Block.UPDATE_CLIENTS);
            } else {
                level.sendBlockUpdated(worldPosition, state, state, 3);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("tank"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("tank").ifPresent(tank::deserialize);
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
            return resource.getFluid() == xpStillFluid() && resource.getFluid() != Fluids.EMPTY;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            sync();
        }
    }
}
