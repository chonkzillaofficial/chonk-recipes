package com.chonkzilla.chonkrecipes.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.api.util.AECableType;
import appeng.helpers.MultiCraftingTracker;
import appeng.parts.AEBasePart;
import com.google.common.collect.ImmutableSet;
import me.kenny.ic2r.core.block.comp.Redstone;
import me.kenny.ic2r.core.block.reactor.tileentity.TileEntityNuclearReactorElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * AE2 cable part attached to an IC2R Nuclear Reactor or Reactor Chamber.
 * Provides live telemetry (EU/t, heat, maxHeat, 6x9 grid), remote on/off via IC2R's Redstone modifier,
 * automatic overheat shutoff, and depleted fuel rod auto-refill with AE2 autocrafting fallback.
 */
public class ReactorLinkPart extends AEBasePart implements IGridTickable, ICraftingRequester {
    public static final double IDLE_AE_PER_TICK = 1.0;
    public static final int MIN_THRESHOLD = 10;
    public static final int MAX_THRESHOLD = 95;
    public static final int DEFAULT_THRESHOLD = 80;

    public static final int STATUS_OK = 0;
    public static final int STATUS_NO_REACTOR = 1;
    public static final int STATUS_OVERHEAT_TRIPPED = 2;
    public static final int STATUS_REFILL_CRAFTING = 3;
    public static final int STATUS_REFILL_NO_FUEL = 4;
    public static final int STATUS_REFILL_STORAGE_FULL = 5;

    private String customName = "";
    private boolean remoteEnabled = false;
    private boolean overheatShutoffEnabled = true;
    private int overheatThresholdPercent = DEFAULT_THRESHOLD;
    private boolean overheatTripped = false;
    private boolean autoRefillEnabled = false;
    private boolean autoCraftEnabled = true;
    private int statusCode = STATUS_OK;

    private final MultiCraftingTracker craftingTracker = new MultiCraftingTracker(this, ReactorTarget.GRID_SLOTS);
    private final IActionSource actionSource = IActionSource.ofMachine(this);
    private final Redstone.IRedstoneModifier redstoneModifier = this::computeRedstoneInput;
    private @Nullable TileEntityNuclearReactorElectric attachedReactor;

    public ReactorLinkPart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode()
            .setIdlePowerUsage(IDLE_AE_PER_TICK)
            .setFlags(GridFlags.REQUIRE_CHANNEL)
            .addService(IGridTickable.class, this)
            .addService(ICraftingRequester.class, this);
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        bch.addBox(3, 3, 12, 13, 13, 16);
        bch.addBox(5, 5, 11, 11, 11, 12);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 4;
    }

    @Override
    public void onNeighborChanged(BlockGetter level, BlockPos pos, BlockPos neighbor) {
        if (!isClientSide()) {
            syncReactorAttachment();
        }
        getHost().markForUpdate();
    }

    @Override
    public void removeFromWorld() {
        detachRedstoneModifier();
        super.removeFromWorld();
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!isClientSide()) {
            TileEntityNuclearReactorElectric reactor = getTargetReactor();
            if (reactor == null) {
                player.sendOverlayMessage(Component.translatable("message.chonk_recipes.reactor_link.no_reactor"));
            } else {
                int pct = ReactorTarget.heatPercent(reactor.getHeat(), reactor.getMaxHeat());
                int eu = (int) Math.round(reactor.getReactorEUEnergyOutput());
                player.sendOverlayMessage(Component.translatable(
                    "message.chonk_recipes.reactor_link.status",
                    displayName(),
                    eu,
                    pct,
                    autoRefillEnabled ? "ON" : "OFF"
                ));
            }
        }
        return true;
    }

    // ---- NBT persistence

    @Override
    public void readFromNBT(ValueInput in) {
        super.readFromNBT(in);
        this.customName = in.getStringOr("custom_name", "");
        this.remoteEnabled = in.getBooleanOr("remote_enabled", false);
        this.overheatShutoffEnabled = in.getBooleanOr("overheat_shutoff", true);
        this.overheatThresholdPercent = clampThreshold(in.getIntOr("overheat_threshold", DEFAULT_THRESHOLD));
        this.overheatTripped = in.getBooleanOr("overheat_tripped", false);
        this.autoRefillEnabled = in.getBooleanOr("auto_refill", false);
        this.autoCraftEnabled = in.getBooleanOr("auto_craft", true);
        in.child("crafting").ifPresent(this.craftingTracker::readFromNBT);
    }

    @Override
    public void writeToNBT(ValueOutput out) {
        super.writeToNBT(out);
        if (!this.customName.isEmpty()) {
            out.putString("custom_name", this.customName);
        }
        out.putBoolean("remote_enabled", this.remoteEnabled);
        out.putBoolean("overheat_shutoff", this.overheatShutoffEnabled);
        out.putInt("overheat_threshold", this.overheatThresholdPercent);
        out.putBoolean("overheat_tripped", this.overheatTripped);
        out.putBoolean("auto_refill", this.autoRefillEnabled);
        out.putBoolean("auto_craft", this.autoCraftEnabled);
        this.craftingTracker.writeToNBT(out.child("crafting"));
    }

    // ---- Reactor resolution & duplicate detection

    public BlockPos targetPos() {
        return getBlockEntity().getBlockPos().relative(getSide());
    }

    public @Nullable TileEntityNuclearReactorElectric getTargetReactor() {
        Level level = getLevel();
        if (level == null) {
            return null;
        }
        return ReactorTarget.findReactor(level, targetPos());
    }

    /**
     * Checks whether any ReactorLinkPart is already attached to the given reactor core or any of its chambers.
     */
    public static @Nullable BlockPos findExistingLink(Level level, TileEntityNuclearReactorElectric reactor, @Nullable ReactorLinkPart ignore) {
        BlockPos core = reactor.getBlockPos();
        for (Direction dir : Direction.values()) {
            BlockPos check = core.relative(dir);
            BlockPos found = findLinkFacing(level, check, dir.getOpposite(), ignore);
            if (found != null) {
                return found;
            }
            // Also check faces of adjacent reactor chambers
            if (ReactorTarget.findReactor(level, check) == reactor) {
                for (Direction chamberDir : Direction.values()) {
                    BlockPos chamberCheck = check.relative(chamberDir);
                    BlockPos chamberFound = findLinkFacing(level, chamberCheck, chamberDir.getOpposite(), ignore);
                    if (chamberFound != null) {
                        return chamberFound;
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable BlockPos findLinkFacing(Level level, BlockPos hostPos, Direction side, @Nullable ReactorLinkPart ignore) {
        IPartHost host = PartHelper.getPartHost(level, hostPos);
        if (host == null) {
            return null;
        }
        IPart part = host.getPart(side);
        if (part instanceof ReactorLinkPart link && link != ignore) {
            return hostPos;
        }
        return null;
    }

    // ---- Redstone modifier & remote control

    private int computeRedstoneInput(int worldInput) {
        if (!getMainNode().isActive()) {
            return 0;
        }
        if (this.overheatTripped) {
            return 0;
        }
        return this.remoteEnabled ? 15 : 0;
    }

    private void syncReactorAttachment() {
        TileEntityNuclearReactorElectric current = getTargetReactor();
        if (current == this.attachedReactor) {
            return;
        }
        detachRedstoneModifier();
        if (current != null && !current.isRemoved()) {
            current.redstone.addRedstoneModifier(this.redstoneModifier);
            current.redstone.update();
            this.attachedReactor = current;
        }
    }

    private void detachRedstoneModifier() {
        if (this.attachedReactor != null) {
            this.attachedReactor.redstone.removeRedstoneModifier(this.redstoneModifier);
            if (!this.attachedReactor.isRemoved()) {
                this.attachedReactor.redstone.update();
            }
            this.attachedReactor = null;
        }
    }

    public void pushRedstoneState() {
        syncReactorAttachment();
        if (this.attachedReactor != null && !this.attachedReactor.isRemoved()) {
            this.attachedReactor.redstone.update();
        }
    }

    // ---- Getters & controls

    public String getLinkLabel() {
        return this.customName;
    }

    public void setLinkLabel(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.length() > 32) {
            clean = clean.substring(0, 32);
        }
        this.customName = clean;
        getHost().markForSave();
    }

    public String displayName() {
        if (!this.customName.isEmpty()) {
            return this.customName;
        }
        BlockPos p = getBlockEntity() != null ? getBlockEntity().getBlockPos() : BlockPos.ZERO;
        return "Reactor (" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")";
    }

    public boolean isRemoteEnabled() {
        return this.remoteEnabled;
    }

    public void setRemoteEnabled(boolean enabled) {
        if (enabled) {
            TileEntityNuclearReactorElectric reactor = getTargetReactor();
            if (reactor != null && isOverheated(reactor)) {
                this.overheatTripped = true;
                this.remoteEnabled = false;
                this.statusCode = STATUS_OVERHEAT_TRIPPED;
                pushRedstoneState();
                getHost().markForSave();
                return;
            }
            this.overheatTripped = false;
            this.remoteEnabled = true;
        } else {
            this.remoteEnabled = false;
        }
        pushRedstoneState();
        getHost().markForSave();
    }

    public boolean isOverheatShutoffEnabled() {
        return this.overheatShutoffEnabled;
    }

    public void setOverheatShutoffEnabled(boolean enabled) {
        this.overheatShutoffEnabled = enabled;
        if (!enabled) {
            this.overheatTripped = false;
        }
        pushRedstoneState();
        getHost().markForSave();
    }

    public int getOverheatThresholdPercent() {
        return this.overheatThresholdPercent;
    }

    public void setOverheatThresholdPercent(int pct) {
        this.overheatThresholdPercent = clampThreshold(pct);
        getHost().markForSave();
    }

    public boolean isOverheatTripped() {
        return this.overheatTripped;
    }

    public boolean isAutoRefillEnabled() {
        return this.autoRefillEnabled;
    }

    public void setAutoRefillEnabled(boolean enabled) {
        this.autoRefillEnabled = enabled;
        getHost().markForSave();
    }

    public boolean isAutoCraftEnabled() {
        return this.autoCraftEnabled;
    }

    public void setAutoCraftEnabled(boolean enabled) {
        this.autoCraftEnabled = enabled;
        getHost().markForSave();
    }

    public int getStatusCode() {
        return this.statusCode;
    }

    public int getActiveCraftCount() {
        return this.craftingTracker.getRequestedJobs().size();
    }

    private static int clampThreshold(int pct) {
        return Math.max(MIN_THRESHOLD, Math.min(MAX_THRESHOLD, pct));
    }

    private boolean isOverheated(TileEntityNuclearReactorElectric reactor) {
        if (!this.overheatShutoffEnabled) {
            return false;
        }
        int maxHeat = reactor.getMaxHeat();
        if (maxHeat <= 0) {
            return false;
        }
        return (long) reactor.getHeat() * 100L >= (long) maxHeat * (long) this.overheatThresholdPercent;
    }

    // ---- Grid ticking: overheat guard + auto-refill

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(5, 5, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        IGrid grid = getMainNode().getGrid();
        if (grid != null && getMainNode().isActive()) {
            performTick(grid);
        } else {
            syncReactorAttachment();
            pushRedstoneState();
        }
        return TickRateModulation.SAME;
    }

    /**
     * Runs one control + overheat + auto-refill cycle. Package-accessible for deterministic smoke tests.
     */
    public void performTick(IGrid grid) {
        syncReactorAttachment();
        TileEntityNuclearReactorElectric reactor = this.attachedReactor;
        if (reactor == null || reactor.isRemoved()) {
            this.statusCode = STATUS_NO_REACTOR;
            return;
        }

        // 1. Overheat shutoff check
        if (isOverheated(reactor)) {
            if (!this.overheatTripped || this.remoteEnabled) {
                this.overheatTripped = true;
                this.remoteEnabled = false;
                getHost().markForSave();
            }
            reactor.redstone.update();
            this.statusCode = STATUS_OVERHEAT_TRIPPED;
        } else {
            reactor.redstone.update();
            this.statusCode = STATUS_OK;
        }

        // 2. Depleted fuel rod auto-refill (+ optional autocrafting fallback)
        if (this.autoRefillEnabled && getLevel() != null) {
            runAutoRefill(grid, reactor, getLevel());
        }
    }

    private void runAutoRefill(IGrid grid, TileEntityNuclearReactorElectric reactor, Level level) {
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergyService energy = grid.getEnergyService();
        ICraftingService crafting = grid.getCraftingService();
        int cols = Math.min(ReactorTarget.MAX_COLS, Math.max(0, reactor.getReactorSize()));

        for (int y = 0; y < ReactorTarget.ROWS; y++) {
            for (int x = 0; x < cols; x++) {
                ItemStack current = reactor.getItemAt(x, y);
                Item freshItem = FuelRodRegistry.getFreshReplacement(current);
                if (freshItem == null) {
                    continue;
                }
                int slotIdx = y * ReactorTarget.MAX_COLS + x;
                AEItemKey depletedKey = AEItemKey.of(current);
                AEItemKey freshKey = AEItemKey.of(freshItem);

                // Ensure ME storage has room for the depleted rod before extracting anything
                if (storage.insert(depletedKey, 1, Actionable.SIMULATE, this.actionSource) < 1) {
                    if (this.statusCode == STATUS_OK) {
                        this.statusCode = STATUS_REFILL_STORAGE_FULL;
                    }
                    continue;
                }

                // Try extracting a fresh rod from ME storage
                long extracted = StorageHelper.poweredExtraction(energy, storage, freshKey, 1, this.actionSource);
                if (extracted >= 1) {
                    StorageHelper.poweredInsert(energy, storage, depletedKey, 1, this.actionSource);
                    reactor.setItemAt(x, y, new ItemStack(freshItem, 1));
                    reactor.setChanged();
                    continue;
                }

                // Out of fresh fuel rods in ME storage: request autocrafting (deduplicated per slot by MultiCraftingTracker)
                if (this.autoCraftEnabled) {
                    this.craftingTracker.handleCrafting(slotIdx, freshKey, 1, level, crafting, this.actionSource);
                    if (this.statusCode == STATUS_OK) {
                        this.statusCode = crafting.isCraftable(freshKey) ? STATUS_REFILL_CRAFTING : STATUS_REFILL_NO_FUEL;
                    }
                } else if (this.statusCode == STATUS_OK) {
                    this.statusCode = STATUS_REFILL_NO_FUEL;
                }
            }
        }
    }

    // ---- ICraftingRequester

    @Override
    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        return this.craftingTracker.getRequestedJobs();
    }

    @Override
    public long insertCraftedItems(ICraftingLink link, AEKey what, long amount, Actionable mode) {
        if (!(what instanceof AEItemKey freshKey) || amount < 1 || !getMainNode().isActive()) {
            return 0;
        }
        IGrid grid = getMainNode().getGrid();
        TileEntityNuclearReactorElectric reactor = getTargetReactor();
        if (grid == null || reactor == null || reactor.isRemoved()) {
            return 0;
        }
        Item expectedDepleted = FuelRodRegistry.getDepletedForFresh(freshKey.getItem());
        if (expectedDepleted == null) {
            return 0;
        }

        int cols = Math.min(ReactorTarget.MAX_COLS, Math.max(0, reactor.getReactorSize()));
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergyService energy = grid.getEnergyService();

        for (int y = 0; y < ReactorTarget.ROWS; y++) {
            for (int x = 0; x < cols; x++) {
                ItemStack slotStack = reactor.getItemAt(x, y);
                if (slotStack != null && !slotStack.isEmpty() && slotStack.getItem() == expectedDepleted) {
                    AEItemKey depletedKey = AEItemKey.of(slotStack);
                    if (storage.insert(depletedKey, 1, Actionable.SIMULATE, this.actionSource) < 1) {
                        return 0;
                    }
                    if (mode == Actionable.MODULATE) {
                        StorageHelper.poweredInsert(energy, storage, depletedKey, 1, this.actionSource);
                        reactor.setItemAt(x, y, freshKey.toStack(1));
                        reactor.setChanged();
                    }
                    return 1;
                }
            }
        }
        return 0;
    }

    @Override
    public void jobStateChange(ICraftingLink link) {
        this.craftingTracker.jobStateChange(link);
    }
}
