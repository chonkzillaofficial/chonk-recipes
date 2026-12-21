package com.chonkzilla.chonkrecipes.ae2;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import me.kenny.ic2r.core.block.reactor.tileentity.TileEntityNuclearReactorElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Container menu for the Nuclear Terminal. Exposes the currently selected reactor's live 6x9 chamber grid
 * alongside the player's inventory and synchronizes live telemetry and controls across all Reactor Links on the grid.
 */
public class NuclearTerminalMenu extends AbstractContainerMenu {
    public static final int GRID_X = 116;
    public static final int GRID_Y = 58;
    public static final int INV_X = 116;
    public static final int INV_Y = 176;

    private final @Nullable NuclearTerminalPart terminal;
    private final Player player;
    private @Nullable BlockPos selectedPos;
    private @Nullable Direction selectedSide;
    private int syncTicker = 0;

    // Client-side synchronized view
    private List<NuclearTerminalPayloads.ReactorEntry> clientEntries = List.of();
    private int clientSelectedIndex = -1;

    /**
     * Client-side copy of the selected reactor's chamber grid. AE2 grid nodes (and thus the ME grid and the
     * Reactor Links on it) only exist on the server, so the client cannot resolve the reactor itself; instead it
     * stores the slot contents the server synchronizes through the normal container slot packets.
     */
    private final NonNullList<ItemStack> clientGrid = NonNullList.withSize(ReactorTarget.GRID_SLOTS, ItemStack.EMPTY);

    private boolean isClientMenu() {
        return this.player.level().isClientSide();
    }

    private final Container reactorProxy = new Container() {
        @Override
        public int getContainerSize() {
            return ReactorTarget.GRID_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            if (isClientMenu()) {
                for (ItemStack s : clientGrid) {
                    if (!s.isEmpty()) return false;
                }
                return true;
            }
            TileEntityNuclearReactorElectric r = activeReactor();
            if (r == null) return true;
            int cols = Math.min(ReactorTarget.MAX_COLS, r.getReactorSize());
            for (int y = 0; y < ReactorTarget.ROWS; y++) {
                for (int x = 0; x < cols; x++) {
                    ItemStack s = r.getItemAt(x, y);
                    if (s != null && !s.isEmpty()) return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int index) {
            if (isClientMenu()) {
                return index >= 0 && index < ReactorTarget.GRID_SLOTS ? clientGrid.get(index) : ItemStack.EMPTY;
            }
            TileEntityNuclearReactorElectric r = activeReactor();
            if (r == null) return ItemStack.EMPTY;
            int x = index % ReactorTarget.MAX_COLS;
            int y = index / ReactorTarget.MAX_COLS;
            if (x >= r.getReactorSize() || y >= ReactorTarget.ROWS) return ItemStack.EMPTY;
            ItemStack s = r.getItemAt(x, y);
            return s == null ? ItemStack.EMPTY : s;
        }

        @Override
        public ItemStack removeItem(int index, int count) {
            if (isClientMenu()) {
                if (index < 0 || index >= ReactorTarget.GRID_SLOTS || count <= 0) return ItemStack.EMPTY;
                ItemStack cur = clientGrid.get(index);
                ItemStack taken = cur.split(count);
                if (cur.isEmpty()) clientGrid.set(index, ItemStack.EMPTY);
                return taken;
            }
            TileEntityNuclearReactorElectric r = activeReactor();
            if (r == null || count <= 0) return ItemStack.EMPTY;
            int x = index % ReactorTarget.MAX_COLS;
            int y = index / ReactorTarget.MAX_COLS;
            if (x >= r.getReactorSize() || y >= ReactorTarget.ROWS) return ItemStack.EMPTY;
            ItemStack cur = r.getItemAt(x, y);
            if (cur == null || cur.isEmpty()) return ItemStack.EMPTY;
            ItemStack taken = cur.split(count);
            r.setItemAt(x, y, cur.isEmpty() ? ItemStack.EMPTY : cur);
            r.setChanged();
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int index) {
            return removeItem(index, 64);
        }

        @Override
        public void setItem(int index, ItemStack stack) {
            if (isClientMenu()) {
                if (index >= 0 && index < ReactorTarget.GRID_SLOTS) {
                    clientGrid.set(index, stack == null ? ItemStack.EMPTY : stack);
                }
                return;
            }
            TileEntityNuclearReactorElectric r = activeReactor();
            if (r == null) return;
            int x = index % ReactorTarget.MAX_COLS;
            int y = index / ReactorTarget.MAX_COLS;
            if (x >= r.getReactorSize() || y >= ReactorTarget.ROWS) return;
            r.setItemAt(x, y, stack == null ? ItemStack.EMPTY : stack);
            r.setChanged();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            TileEntityNuclearReactorElectric r = activeReactor();
            if (r != null) {
                r.setChanged();
            }
        }

        @Override
        public boolean stillValid(Player p) {
            return NuclearTerminalMenu.this.stillValid(p);
        }

        @Override
        public void clearContent() {
        }
    };

    /** Client constructor from IMenuTypeExtension. */
    public NuclearTerminalMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, resolveClientTerminal(playerInv, buf));
    }

    private static @Nullable NuclearTerminalPart resolveClientTerminal(Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Direction side = buf.readEnum(Direction.class);
        IPartHost host = PartHelper.getPartHost(inv.player.level(), pos);
        if (host != null) {
            IPart part = host.getPart(side);
            if (part instanceof NuclearTerminalPart term) {
                return term;
            }
        }
        return null;
    }

    /** Server constructor. */
    public NuclearTerminalMenu(int containerId, Inventory playerInv, @Nullable NuclearTerminalPart terminal) {
        super(NuclearAe2.NUCLEAR_TERMINAL_MENU.get(), containerId);
        this.terminal = terminal;
        this.player = playerInv.player;

        // 54 reactor slots (6 rows x 9 columns)
        for (int y = 0; y < ReactorTarget.ROWS; y++) {
            for (int x = 0; x < ReactorTarget.MAX_COLS; x++) {
                int col = x;
                int slotIdx = y * ReactorTarget.MAX_COLS + x;
                addSlot(new Slot(reactorProxy, slotIdx, GRID_X + x * 18, GRID_Y + y * 18) {
                    @Override
                    public boolean isActive() {
                        return col < activeColumnCount();
                    }

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        if (col >= activeColumnCount()) return false;
                        TileEntityNuclearReactorElectric r = activeReactor();
                        if (r != null) {
                            return r.reactorSlot.accepts(stack);
                        }
                        return true;
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
            }
        }

        // Player inventory (27 slots)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        // Player hotbar (9 slots)
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, INV_X + col * 18, INV_Y + 58));
        }

        if (player instanceof ServerPlayer sp) {
            selectDefaultLink();
            sendSync(sp);
        }
    }

    private void selectDefaultLink() {
        if (this.terminal == null) return;
        List<ReactorLinkPart> links = this.terminal.listReactorLinks();
        if (!links.isEmpty()) {
            ReactorLinkPart first = links.get(0);
            this.selectedPos = first.getBlockEntity().getBlockPos();
            this.selectedSide = first.getSide();
        }
    }

    public @Nullable ReactorLinkPart activeLink() {
        if (this.terminal == null) return null;
        List<ReactorLinkPart> links = this.terminal.listReactorLinks();
        if (links.isEmpty()) return null;
        if (this.selectedPos != null && this.selectedSide != null) {
            for (ReactorLinkPart link : links) {
                if (link.getBlockEntity().getBlockPos().equals(this.selectedPos) && link.getSide() == this.selectedSide) {
                    return link;
                }
            }
        }
        ReactorLinkPart fallback = links.get(0);
        this.selectedPos = fallback.getBlockEntity().getBlockPos();
        this.selectedSide = fallback.getSide();
        return fallback;
    }

    public @Nullable TileEntityNuclearReactorElectric activeReactor() {
        ReactorLinkPart link = activeLink();
        return link != null ? link.getTargetReactor() : null;
    }

    public int activeColumnCount() {
        if (this.player.level().isClientSide()) {
            NuclearTerminalPayloads.ReactorEntry sel = getClientSelectedEntry();
            return (sel != null && sel.linked()) ? sel.columns() : 0;
        }
        TileEntityNuclearReactorElectric r = activeReactor();
        return r != null ? Math.min(ReactorTarget.MAX_COLS, r.getReactorSize()) : 0;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.player instanceof ServerPlayer sp) {
            this.syncTicker++;
            if (this.syncTicker >= 5) {
                this.syncTicker = 0;
                sendSync(sp);
            }
        }
    }

    public void sendSync(ServerPlayer sp) {
        if (this.terminal == null) return;
        List<ReactorLinkPart> links = this.terminal.listReactorLinks();
        List<NuclearTerminalPayloads.ReactorEntry> entries = new ArrayList<>(links.size());
        int selIdx = -1;
        for (int i = 0; i < links.size(); i++) {
            ReactorLinkPart link = links.get(i);
            BlockPos pos = link.getBlockEntity().getBlockPos();
            Direction side = link.getSide();
            if (pos.equals(this.selectedPos) && side == this.selectedSide) {
                selIdx = i;
            }
            TileEntityNuclearReactorElectric r = link.getTargetReactor();
            boolean linked = r != null && !r.isRemoved();
            entries.add(new NuclearTerminalPayloads.ReactorEntry(
                pos,
                side,
                link.displayName(),
                linked,
                linked && r.produceEnergy(),
                linked ? r.getReactorEUEnergyOutput() : 0.0,
                linked ? r.getHeat() : 0,
                linked ? r.getMaxHeat() : 10000,
                linked ? Math.min(ReactorTarget.MAX_COLS, r.getReactorSize()) : 0,
                linked && r.isFluidCooled(),
                link.isRemoteEnabled(),
                link.isOverheatShutoffEnabled(),
                link.getOverheatThresholdPercent(),
                link.isOverheatTripped(),
                link.isAutoRefillEnabled(),
                link.isAutoCraftEnabled(),
                link.getActiveCraftCount(),
                link.getStatusCode()
            ));
        }
        if (selIdx == -1 && !entries.isEmpty()) {
            selIdx = 0;
            this.selectedPos = entries.get(0).pos();
            this.selectedSide = entries.get(0).side();
        }
        PacketDistributor.sendToPlayer(sp, new NuclearTerminalPayloads.StateSync(this.containerId, selIdx, entries));
    }

    public void applyClientSync(int selectedIndex, List<NuclearTerminalPayloads.ReactorEntry> entries) {
        this.clientEntries = entries;
        this.clientSelectedIndex = selectedIndex;
    }

    public List<NuclearTerminalPayloads.ReactorEntry> getClientEntries() {
        return this.clientEntries;
    }

    public int getClientSelectedIndex() {
        return this.clientSelectedIndex;
    }

    public NuclearTerminalPayloads.@Nullable ReactorEntry getClientSelectedEntry() {
        if (this.clientSelectedIndex >= 0 && this.clientSelectedIndex < this.clientEntries.size()) {
            return this.clientEntries.get(this.clientSelectedIndex);
        }
        return null;
    }

    public void handleControlAction(ServerPlayer sp, NuclearTerminalPayloads.ControlAction msg) {
        if (msg.action() == NuclearTerminalPayloads.ACTION_SELECT_LINK) {
            this.selectedPos = msg.pos();
            this.selectedSide = msg.side();
            sendSync(sp);
            broadcastFullState();
            return;
        }
        ReactorLinkPart link = activeLink();
        if (link == null) {
            sendSync(sp);
            return;
        }
        switch (msg.action()) {
            case NuclearTerminalPayloads.ACTION_TOGGLE_POWER -> link.setRemoteEnabled(!link.isRemoteEnabled());
            case NuclearTerminalPayloads.ACTION_TOGGLE_OVERHEAT -> link.setOverheatShutoffEnabled(!link.isOverheatShutoffEnabled());
            case NuclearTerminalPayloads.ACTION_ADJUST_THRESHOLD -> link.setOverheatThresholdPercent(link.getOverheatThresholdPercent() + msg.intArg());
            case NuclearTerminalPayloads.ACTION_TOGGLE_AUTO_REFILL -> link.setAutoRefillEnabled(!link.isAutoRefillEnabled());
            case NuclearTerminalPayloads.ACTION_TOGGLE_AUTO_CRAFT -> link.setAutoCraftEnabled(!link.isAutoCraftEnabled());
            case NuclearTerminalPayloads.ACTION_RENAME_LINK -> link.setLinkLabel(msg.textArg());
            default -> {}
        }
        sendSync(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < ReactorTarget.GRID_SLOTS) {
            // Move from reactor grid to player inventory
            if (!moveItemStackTo(stack, ReactorTarget.GRID_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Move from player inventory into first active accepting reactor slot
            int cols = activeColumnCount();
            boolean moved = false;
            for (int y = 0; y < ReactorTarget.ROWS && !stack.isEmpty(); y++) {
                for (int x = 0; x < cols && !stack.isEmpty(); x++) {
                    Slot target = this.slots.get(y * ReactorTarget.MAX_COLS + x);
                    if (target.isActive() && !target.hasItem() && target.mayPlace(stack)) {
                        target.setByPlayer(stack.split(1));
                        moved = true;
                        break;
                    }
                }
                if (moved) break;
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.terminal == null) {
            return true;
        }
        if (this.terminal.getBlockEntity() == null || this.terminal.getBlockEntity().isRemoved()) {
            return false;
        }
        BlockPos pos = this.terminal.getBlockEntity().getBlockPos();
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
