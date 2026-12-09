package com.chonkzilla.chonkrecipes.solar;

import me.kenny.ic2r.api.energy.EnergyNet;
import me.kenny.ic2r.api.energy.tile.IEnergyAcceptor;
import me.kenny.ic2r.api.energy.tile.IMultiEnergySource;
import me.kenny.ic2r.api.item.ElectricItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import org.jspecify.annotations.Nullable;

/**
 * A Chonk solar panel: an IC2R energy-net source that makes its tier's day output
 * under open sky in daylight, and its night output at night or in rain/snow.
 * Energy goes into a small buffer; the charge slot is topped up first, then the
 * energy net draws the rest in packets no larger than the panel's voltage tier.
 */
public class SolarPanelBlockEntity extends BlockEntity implements IMultiEnergySource, MenuProvider {
    public static final int STATUS_NO_SKY = 0;
    public static final int STATUS_DAY = 1;
    public static final int STATUS_NIGHT = 2;
    public static final int STATUS_RAIN = 3;
    /** How often sky and weather are re-read. */
    private static final int CHECK_INTERVAL = 20;
    public static final int DATA_COUNT = 6;
    /** Save key for the stored EU; also what a wrench-picked-up panel item carries. */
    public static final String ENERGY_KEY = "Energy";

    private final SolarPanelTier tier;
    private final SimpleContainer charge = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            SolarPanelBlockEntity.this.setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return isChargeable(stack);
        }
    };
    private double stored;
    private int status = STATUS_NO_SKY;
    private int ticker;
    private boolean addedToEnet;
    /** EU handed to the energy net since load (tests and debugging). */
    private double emittedTotal;
    private double generatedTotal;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            int energy = (int) SolarPanelBlockEntity.this.stored;
            return switch (index) {
                case 0 -> SolarPanelBlockEntity.this.currentOutput();
                case 1 -> SolarPanelBlockEntity.this.status;
                case 2 -> energy & 0xFFFF;
                case 3 -> energy >>> 16;
                case 4 -> SolarPanelBlockEntity.this.tier.ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SolarPanels.BLOCK_ENTITY.get(), pos, state);
        this.tier = state.getBlock() instanceof SolarPanelBlock panel ? panel.tier() : SolarPanelTier.ADVANCED;
        this.ticker = (int) (pos.asLong() & 15);
    }

    public static boolean isChargeable(ItemStack stack) {
        return !stack.isEmpty() && ElectricItem.manager != null && ElectricItem.manager.getMaxCharge(stack) > 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity be) {
        be.tick(level);
    }

    private void tick(Level level) {
        if (!this.addedToEnet && EnergyNet.instance != null) {
            EnergyNet.instance.addBlockEntityTile(this);
            this.addedToEnet = true;
            this.updateStatus(level);
        }
        if (++this.ticker % CHECK_INTERVAL == 0) {
            this.updateStatus(level);
            this.setChanged();
        }
        int output = this.currentOutput();
        if (output > 0) {
            double before = this.stored;
            this.stored = Math.min(this.tier.capacity, this.stored + output);
            this.generatedTotal += this.stored - before;
        }
        ItemStack stack = this.charge.getItem(0);
        if (this.stored > 0 && isChargeable(stack)) {
            this.stored -= ElectricItem.manager.charge(stack, this.stored, this.tier.sourceTier, false, false);
        }
    }

    private void updateStatus(Level level) {
        BlockPos above = this.worldPosition.above();
        if (!level.dimensionType().hasSkyLight() || !level.canSeeSky(above)) {
            this.status = STATUS_NO_SKY;
        } else if (level.isRaining() && level.getBiome(above).value().hasPrecipitation()) {
            this.status = STATUS_RAIN;
        } else if (level.isBrightOutside()) {
            this.status = STATUS_DAY;
        } else {
            this.status = STATUS_NIGHT;
        }
    }

    public int currentOutput() {
        return switch (this.status) {
            case STATUS_DAY -> this.tier.dayOutput;
            case STATUS_NIGHT, STATUS_RAIN -> this.tier.nightOutput;
            default -> 0;
        };
    }

    public SolarPanelTier tier() {
        return this.tier;
    }

    public int status() {
        return this.status;
    }

    public double stored() {
        return this.stored;
    }

    /** Sets the buffer directly (tests). */
    public void setStored(double stored) {
        this.stored = Math.max(0, Math.min(this.tier.capacity, stored));
    }

    public double emittedTotal() {
        return this.emittedTotal;
    }

    public double generatedTotal() {
        return this.generatedTotal;
    }

    public SimpleContainer chargeSlot() {
        return this.charge;
    }

    // ---- IC2R energy source

    @Override
    public double getOfferedEnergy() {
        return Math.min(this.stored, this.tier.maxPerTick());
    }

    @Override
    public void drawEnergy(double amount) {
        this.stored = Math.max(0, this.stored - amount);
        this.emittedTotal += amount;
    }

    @Override
    public int getSourceTier() {
        return this.tier.sourceTier;
    }

    @Override
    public boolean sendMultipleEnergyPackets() {
        return this.tier.packets > 1;
    }

    @Override
    public int getMultipleEnergyPacketAmount() {
        return this.tier.packets;
    }

    @Override
    public boolean emitsEnergyTo(IEnergyAcceptor receiver, Direction side) {
        return true;
    }

    @Override
    public void setRemoved() {
        if (this.addedToEnet && EnergyNet.instance != null) {
            EnergyNet.instance.removeTile(this);
        }
        this.addedToEnet = false;
        super.setRemoved();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this.charge);
        }
    }

    // ---- save / load

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.stored = Math.min(this.tier.capacity, Math.max(0, input.getDoubleOr(ENERGY_KEY, 0)));
        this.charge.setItem(0, input.read("Charge", ItemStack.CODEC).orElse(ItemStack.EMPTY));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble(ENERGY_KEY, this.stored);
        ItemStack stack = this.charge.getItem(0);
        if (!stack.isEmpty()) {
            output.store("Charge", ItemStack.CODEC, stack);
        }
    }

    // ---- GUI

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SolarPanelMenu(containerId, inventory, this, this.charge, this.data);
    }
}
