package com.chonkzilla.chonkrecipes.bc;

import java.io.IOException;

import buildcraft.lib.compat.NbtCompat;
import buildcraft.lib.internal.core.EnumPipePart;
import buildcraft.lib.misc.EntityUtil;
import buildcraft.lib.net.BCNetworkSide;
import buildcraft.lib.net.BCPacketContext;
import buildcraft.transport.internal.IItemPluggable;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.IPipeHolder.PipeMessageReceiver;
import buildcraft.transport.internal.pipe.PipeFaceTex;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWood;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Engineered Wooden Extraction Pipe: a normal BuildCraft wooden extraction pipe (items or fluids,
 * same facing rules, same wrench rotation) with four redstone engines built in. Right-click opens
 * a GUI with an on/off switch. While it is on, the pipe powers itself exactly like a wooden pipe
 * with four warmed-up redstone engines attached: each virtual engine stores up to 1 MJ, makes
 * 0.05 MJ per tick, and delivers one pulse per piston stroke at the stroke midpoint. No real
 * engines, redstone or fuel are needed. Real engines attached to the pipe still work and add to it.
 *
 * <p>The virtual engines run at a redstone engine's warm heat level (piston speed 0.16 * 0.8 / 2),
 * so the pipe starts at full speed instead of spending about three minutes warming up.</p>
 */
public class PipeBehaviourEngineeredWood extends PipeBehaviourWood implements MenuProvider {
    public static final int VIRTUAL_ENGINES = 4;
    /** Redstone engine output while powered (BC: MICRO_MJ_PER_MJ / 20 per tick). */
    public static final long ENGINE_OUTPUT_PER_TICK = 1_000_000L / 20;
    /** Redstone engine buffer and max extract per pulse (BC: 1 MJ). */
    public static final long ENGINE_MAX_POWER = 1_000_000L;
    /**
     * BC server piston speed is 0.16 * heatLevel, and the redstone engine halves it. A warm redstone
     * engine settles at heatLevel ~0.8, so one stroke is 16 ticks with the pulse on tick 8.
     */
    public static final double ENGINE_PISTON_SPEED = 0.16 * 0.8 / 2;

    /** BC model-key face tex when Extraction is on (index {@link EngineeredPipeGeometry#TEX_INDEX_ON}). */
    private static final PipeFaceTex TEX_ON = PipeFaceTex.get(EngineeredPipeGeometry.TEX_INDEX_ON);
    /** Face tex for the side the pipe extracts from, ON or OFF (BuildCraft wooden pipe "_filled"). */
    private static final PipeFaceTex TEX_FILLED = PipeFaceTex.get(EngineeredPipeGeometry.TEX_INDEX_FILLED);

    public boolean enabled = false;
    private final long[] enginePower = new long[VIRTUAL_ENGINES];
    private final double[] engineProgress = new double[VIRTUAL_ENGINES];
    private final int[] enginePart = new int[VIRTUAL_ENGINES];
    /** Total MJ (micro) the virtual engines have handed to the pipe; read by the harness. */
    public long deliveredPower = 0L;
    /** Pulses that moved something; read by the harness. */
    public long pulses = 0L;

    public PipeBehaviourEngineeredWood(IPipe pipe) {
        super(pipe);
    }

    public PipeBehaviourEngineeredWood(IPipe pipe, CompoundTag nbt) {
        super(pipe, nbt);
        this.enabled = NbtCompat.getBoolean(nbt, "engineered_on");
        resetEngines();
    }

    @Override
    public CompoundTag writeToNbt() {
        CompoundTag nbt = super.writeToNbt();
        nbt.putBoolean("engineered_on", this.enabled);
        return nbt;
    }

    private void resetEngines() {
        for (int i = 0; i < VIRTUAL_ENGINES; i++) {
            this.enginePower[i] = 0L;
            this.engineProgress[i] = 0.0;
            this.enginePart[i] = 0;
        }
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setEnabled(boolean on) {
        if (this.enabled != on) {
            this.enabled = on;
            if (!on) {
                resetEngines();
            }
            markDirty();
            // Same path BC uses when a wooden pipe's facing (and thus clear/filled
            // texture) changes: behaviour payload + client model refresh.
            if (this.pipe != null && this.pipe.getHolder() != null
                && this.pipe.getHolder().getPipeWorld() != null
                && !this.pipe.getHolder().getPipeWorld().isClientSide()) {
                this.pipe.getHolder().scheduleNetworkUpdate(PipeMessageReceiver.BEHAVIOUR);
            }
        }
    }

    @Override
    public PipeFaceTex getTextureData(Direction face) {
        if (face != null && face == getCurrentDir()) {
            return TEX_FILLED;
        }
        return this.enabled ? TEX_ON : super.getTextureData(face);
    }

    @Override
    public void writePayload(FriendlyByteBuf buffer, BCNetworkSide side) {
        super.writePayload(buffer, side);
        if (side == BCNetworkSide.SERVER) {
            buffer.writeBoolean(this.enabled);
        }
    }

    @Override
    public void readPayload(FriendlyByteBuf buffer, BCNetworkSide side, BCPacketContext ctx) throws IOException {
        super.readPayload(buffer, side, ctx);
        if (side == BCNetworkSide.CLIENT) {
            this.enabled = buffer.readBoolean();
        }
    }

    private void markDirty() {
        if (this.pipe != null && this.pipe.getHolder() != null && this.pipe.getHolder().getPipeTile() != null) {
            this.pipe.getHolder().getPipeTile().setChanged();
        }
    }

    @Override
    public void onTick() {
        super.onTick();
        if (!this.enabled || this.pipe.getHolder().getPipeWorld().isClientSide()) {
            return;
        }
        for (int i = 0; i < VIRTUAL_ENGINES; i++) {
            tickEngine(i);
        }
    }

    /** Mirrors TileEngineBase_BC8.update() for a powered redstone engine facing a pulsed (wooden pipe) receiver. */
    private void tickEngine(int i) {
        this.enginePower[i] = Math.min(ENGINE_MAX_POWER, this.enginePower[i] + ENGINE_OUTPUT_PER_TICK);
        if (this.enginePart[i] != 0) {
            this.engineProgress[i] += ENGINE_PISTON_SPEED;
            if (this.engineProgress[i] > 0.5 && this.enginePart[i] == 1) {
                this.enginePart[i] = 2;
                pulse(i);
            } else if (this.engineProgress[i] >= 1) {
                this.engineProgress[i] = 0;
                this.enginePart[i] = 0;
            }
        } else if (getCurrentDir() != null && wouldAccept(this.enginePower[i])) {
            this.enginePart[i] = 1;
        }
    }

    /** What a wooden pipe's MJ receiver takes from {@code power}: the same call a real engine pulse ends in. */
    private long insert(long power, boolean simulate) {
        return power - receivePower(power, simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
    }

    /** Same as TileEngineBase_BC8.getPowerToExtract(false): what the pipe would take right now. */
    private long simulateAccepted(long power) {
        long available = Math.min(power, ENGINE_MAX_POWER);
        if (available <= 0) {
            return 0L;
        }
        long accepted = insert(available, true);
        return Math.max(0L, Math.min(available, accepted));
    }

    private boolean wouldAccept(long power) {
        return simulateAccepted(power) > 0;
    }

    /** Same as TileEngineBase_BC8.sendPower(): simulate first, then offer exactly that much. */
    private void pulse(int i) {
        if (getCurrentDir() == null) {
            return;
        }
        long offered = simulateAccepted(this.enginePower[i]);
        if (offered <= 0) {
            return;
        }
        long used = Math.max(0L, Math.min(offered, insert(offered, false)));
        this.enginePower[i] -= used;
        this.deliveredPower += used;
        this.pulses++;
    }

    @Override
    public boolean onPipeActivate(Player player, BlockHitResult trace, Level level, EnumPipePart part) {
        if (EntityUtil.getWrenchHand(player) != null) {
            return super.onPipeActivate(player, trace, level, part);
        }
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!held.isEmpty() && held.getItem() instanceof IItemPluggable) {
            return false;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(this, buffer -> buffer.writeBlockPos(this.pipe.getHolder().getPipePos()));
        }
        return true;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EngineeredPipeMenu(id, inventory, this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(this.pipe.getDefinition().identifier.toLanguageKey("pipe"));
    }

    @Override
    public void getDebugInfo(java.util.List<String> left, java.util.List<String> right, Direction side) {
        super.getDebugInfo(left, right, side);
        left.add("Engineered = " + (this.enabled ? "on" : "off"));
    }
}
