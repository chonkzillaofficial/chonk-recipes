package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredWood;

import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Set;

/**
 * Dedicated-server half of the multiplayer Engineered Pipe harness. Builds a small flat scene,
 * puts the joining player in survival mode next to it and logs the pipe's server-side state.
 * Enabled with {@code -Dchonk.test=engpipemp}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class EngineeredPipeMpServerTest {
    public static final BlockPos PIPE = new BlockPos(-1, -60, 0);
    public static final BlockPos LONE_ITEM = new BlockPos(1, -60, 2);
    public static final BlockPos FLUID_TANK = new BlockPos(-3, -60, 2);
    public static final BlockPos LONE_FLUID_NEXT_TO_TANK = new BlockPos(-3, -60, 2);
    static ServerLevel level;
    static Boolean lastEnabled;
    static Object lastDir;

    private static boolean enabled() {
        return "engpipemp".equals(System.getProperty("chonk.test"));
    }

    private static void log(String s) {
        System.out.println("CHONKTEST ENGPIPEMP SERVER " + s);
    }

    private static void place(BlockPos pos, ItemStack stack) {
        level.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof TilePipeHolder t) {
            t.onPlacedBy(null, stack);
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!enabled()) {
            return;
        }
        level = event.getServer().overworld();
        level.setChunkForced(0, 0, true);
        level.setChunkForced(-1, 0, true);
        if (Boolean.getBoolean("chonk.engpipemp.reuse") && level.getBlockEntity(PIPE) instanceof TilePipeHolder) {
            log("scene built (reused from saved world), pipe at " + PIPE);
            return;
        }
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                level.setBlock(new BlockPos(x, -61, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                for (int y = -60; y <= -55; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(PIPE.west(), Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(PIPE.north(), Blocks.CHEST.defaultBlockState(), 3);
        place(PIPE, new ItemStack(EngineeredPipes.ITEM.get()));
        place(PIPE.east(), new ItemStack(BCTransportItems.PIPE_ITEM_WOOD.get()));
        place(PIPE.east(2), new ItemStack(BCTransportItems.PIPE_ITEM_COBBLE.get()));
        for (BlockPos q : new BlockPos[] {PIPE, PIPE.east(), PIPE.east(2)}) {
            if (level.getBlockEntity(q) instanceof TilePipeHolder t) {
                t.neighbourBlockChanged(level.getBlockState(q), q, false);
            }
        }
        // A lone engineered item pipe with nothing around it, and an engineered fluid pipe next to a tank.
        place(LONE_ITEM, new ItemStack(EngineeredPipes.ITEM.get()));
        level.setBlock(FLUID_TANK.west(), buildcraft.factory.BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState(), 3);
        place(FLUID_TANK, new ItemStack(EngineeredPipes.FLUID.get()));
        for (BlockPos q : new BlockPos[] {LONE_ITEM, FLUID_TANK}) {
            if (level.getBlockEntity(q) instanceof TilePipeHolder t) {
                t.neighbourBlockChanged(level.getBlockState(q), q, false);
            }
        }
        log("scene built, pipe at " + PIPE);
    }

    static ServerPlayer pending;
    static int pendingTicks;

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!enabled() || !(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        sp.getAbilities().invulnerable = true;
        sp.onUpdateAbilities();
        pending = sp;
        pendingTicks = 100;
        log("player " + sp.getGameProfile().name() + " joined at " + sp.blockPosition() + ", setup in 100 ticks");
    }

    private static void setupPlayer(ServerPlayer sp) {
        sp.setGameMode(GameType.SURVIVAL);
        sp.getInventory().clearContent();
        String[] ids = {"chonk_recipes:chonk_wrench", "ic2r:wrench", "buildcraftcore:wrench"};
        for (int i = 0; i < ids.length; i++) {
            var it = BuiltInRegistries.ITEM.get(Identifier.parse(ids[i]));
            sp.getInventory().setItem(i, it.isPresent() ? new ItemStack(it.get().value()) : ItemStack.EMPTY);
        }
        sp.teleportTo(level, PIPE.getX() + 0.5, PIPE.getY(), PIPE.getZ() + 3.5, Set.of(), 180f, 10f, false);
        log("player set up: survival, at pipe, pos=" + sp.blockPosition() + " dim=" + sp.level().dimension());
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void rightClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!enabled() || event.getLevel().isClientSide()) {
            return;
        }
        var p = event.getEntity();
        log("RightClickBlock pos=" + event.getPos() + " hand=" + event.getHand() + " item=" + p.getItemInHand(event.getHand()).getItem()
            + " canceled=" + event.isCanceled() + " player=" + p.blockPosition() + " mode=" + ((ServerPlayer) p).gameMode.getGameModeForPlayer()
            + " dist2=" + p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(event.getPos())));
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (enabled() && event.getEntity().level().getServer() != null) {
            log("player left, halting");
            event.getEntity().level().getServer().halt(false);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!enabled() || level == null) {
            return;
        }
        if (pending != null && --pendingTicks <= 0) {
            setupPlayer(pending);
            pending = null;
        }
        if (level.getBlockEntity(PIPE) instanceof TilePipeHolder t && t.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredWood b) {
            Object dir = b.getCurrentDir();
            if (lastEnabled == null || lastEnabled != b.isEnabled() || !java.util.Objects.equals(lastDir, dir)) {
                lastEnabled = b.isEnabled();
                lastDir = dir;
                log("pipe state: enabled=" + lastEnabled + " dir=" + dir);
            }
        }
    }
}
