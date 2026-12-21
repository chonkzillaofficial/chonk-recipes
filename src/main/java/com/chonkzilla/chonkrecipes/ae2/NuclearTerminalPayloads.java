package com.chonkzilla.chonkrecipes.ae2;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

/**
 * Client <-> server network packets for the Nuclear Terminal GUI.
 */
public final class NuclearTerminalPayloads {
    private NuclearTerminalPayloads() {
    }

    public static final int ACTION_SELECT_LINK = 0;
    public static final int ACTION_TOGGLE_POWER = 1;
    public static final int ACTION_TOGGLE_OVERHEAT = 2;
    public static final int ACTION_ADJUST_THRESHOLD = 3;
    public static final int ACTION_TOGGLE_AUTO_REFILL = 4;
    public static final int ACTION_TOGGLE_AUTO_CRAFT = 5;
    public static final int ACTION_RENAME_LINK = 6;

    public record ReactorEntry(
        BlockPos pos,
        Direction side,
        String name,
        boolean linked,
        boolean running,
        double euPerTick,
        int heat,
        int maxHeat,
        int columns,
        boolean fluidCooled,
        boolean remoteEnabled,
        boolean overheatShutoff,
        int overheatThreshold,
        boolean overheatTripped,
        boolean autoRefill,
        boolean autoCraft,
        int activeCrafts,
        int statusCode
    ) {
        public static void write(FriendlyByteBuf buf, ReactorEntry e) {
            buf.writeBlockPos(e.pos);
            buf.writeEnum(e.side);
            buf.writeUtf(e.name, 64);
            buf.writeBoolean(e.linked);
            buf.writeBoolean(e.running);
            buf.writeDouble(e.euPerTick);
            buf.writeVarInt(e.heat);
            buf.writeVarInt(e.maxHeat);
            buf.writeVarInt(e.columns);
            buf.writeBoolean(e.fluidCooled);
            buf.writeBoolean(e.remoteEnabled);
            buf.writeBoolean(e.overheatShutoff);
            buf.writeVarInt(e.overheatThreshold);
            buf.writeBoolean(e.overheatTripped);
            buf.writeBoolean(e.autoRefill);
            buf.writeBoolean(e.autoCraft);
            buf.writeVarInt(e.activeCrafts);
            buf.writeVarInt(e.statusCode);
        }

        public static ReactorEntry read(FriendlyByteBuf buf) {
            return new ReactorEntry(
                buf.readBlockPos(),
                buf.readEnum(Direction.class),
                buf.readUtf(64),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt()
            );
        }
    }

    public record StateSync(int containerId, int selectedIndex, List<ReactorEntry> entries) implements CustomPacketPayload {
        public static final Type<StateSync> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "nuclear_terminal_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateSync> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeVarInt(msg.containerId);
                buf.writeVarInt(msg.selectedIndex);
                buf.writeVarInt(msg.entries.size());
                for (ReactorEntry e : msg.entries) {
                    ReactorEntry.write(buf, e);
                }
            },
            buf -> {
                int cid = buf.readVarInt();
                int sel = buf.readVarInt();
                int n = buf.readVarInt();
                List<ReactorEntry> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    list.add(ReactorEntry.read(buf));
                }
                return new StateSync(cid, sel, list);
            }
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ControlAction(int containerId, int action, BlockPos pos, Direction side, int intArg, String textArg) implements CustomPacketPayload {
        public static final Type<ControlAction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "nuclear_terminal_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ControlAction> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeVarInt(msg.containerId);
                buf.writeVarInt(msg.action);
                buf.writeBlockPos(msg.pos);
                buf.writeEnum(msg.side);
                buf.writeVarInt(msg.intArg);
                buf.writeUtf(msg.textArg, 64);
            },
            buf -> new ControlAction(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBlockPos(),
                buf.readEnum(Direction.class),
                buf.readVarInt(),
                buf.readUtf(64)
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(StateSync.TYPE, StateSync.STREAM_CODEC, NuclearTerminalPayloads::handleClientSync);
        registrar.playToServer(ControlAction.TYPE, ControlAction.STREAM_CODEC, NuclearTerminalPayloads::handleServerAction);
    }

    private static void handleClientSync(StateSync payload, IPayloadContext context) {
        Player player = context.player();
        if (player != null && player.containerMenu instanceof NuclearTerminalMenu menu && menu.containerId == payload.containerId) {
            menu.applyClientSync(payload.selectedIndex, payload.entries);
        }
    }

    private static void handleServerAction(ControlAction payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sp
            && sp.containerMenu instanceof NuclearTerminalMenu menu
            && menu.containerId == payload.containerId
            && menu.stillValid(sp)) {
            menu.handleControlAction(sp, payload);
        }
    }
}
