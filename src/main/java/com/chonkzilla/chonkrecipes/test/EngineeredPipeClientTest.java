package com.chonkzilla.chonkrecipes.test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeMenu;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipeScreen;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredWood;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.lib.update.client.UpdateWarningScreen;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client harness for the Engineered Wooden Extraction Pipe: real GUI open, real button click,
 * screenshots. Enabled with {@code -Dchonk.test=engpipeclient}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes", value = Dist.CLIENT)
public final class EngineeredPipeClientTest {
    record Step(String name, Runnable action, int waitTicks, String shot, Supplier<String> check) {}

    private static final List<Step> steps = new ArrayList<>();
    private static final List<String> results = new ArrayList<>();
    private static int stepIndex, wait, ticks, totalTicks;
    private static boolean started, finished;
    private static File dir;
    private static BlockPos pipePos, offPipePos, fluidPipePos, offFluidPos, chestPos;
    private static int chestBefore;

    private static boolean enabled() {
        return "engpipeclient".equals(System.getProperty("chonk.test"));
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void log(String s) {
        results.add(s);
        System.out.println("CHONKTEST ENGPIPECLIENT " + s);
        try {
            File out = new File(dir, "chonk-engpipe");
            out.mkdirs();
            Files.write(new File(out, "results.txt").toPath(), results);
        } catch (Exception ignored) {
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!enabled() || finished) {
            return;
        }
        if (dir == null) {
            dir = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().toFile();
        }
        ticks++;
        Minecraft mc = mc();
        if (!started) {
            // BC 8.0.32 is out; the 8.0.31 jar opens a blocking update warning
            // over the title screen until Continue or Ignore is pressed.
            if (mc.gui.overlay() == null && mc.gui.screen() instanceof UpdateWarningScreen warning) {
                warning.onClose();
                return;
            }
            if (mc.gui.screen() instanceof TitleScreen && ticks > 40) {
                started = true;
                log("boot: title screen, starting world");
                LevelSettings settings = new LevelSettings("engpipe-test", GameType.CREATIVE,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("engpipe-test-" + System.currentTimeMillis(), settings,
                    new WorldOptions(20261207L, false, false), WorldPresets::createTestWorldDimensions, mc.gui.screen());
                ticks = 0;
            } else if (ticks > 20 * 600) {
                log("FAIL boot: no title screen, screen=" + mc.gui.screen() + " overlay=" + mc.gui.overlay());
                quit();
            }
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            if (ticks > 20 * 300) {
                log("FAIL world did not load");
                quit();
            }
            return;
        }
        if (steps.isEmpty()) {
            if (ticks < 100) {
                return;
            }
            log("PASS world loaded");
            buildSteps();
        }
        if (++totalTicks > 20 * 600) {
            log("FAIL watchdog at step " + stepIndex);
            quit();
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (stepIndex > 0) {
            Step prev = steps.get(stepIndex - 1);
            if (prev.shot() != null) {
                Screenshot.grab(dir, prev.shot(), mc.gameRenderer.mainRenderTarget(), 1, c -> {});
            }
            if (prev.check() != null) {
                String r;
                try {
                    r = prev.check().get();
                } catch (Throwable t) {
                    r = "FAIL " + prev.name() + ": check threw " + t;
                    t.printStackTrace();
                }
                log(r);
            }
        }
        if (stepIndex >= steps.size()) {
            quit();
            return;
        }
        Step s = steps.get(stepIndex++);
        try {
            s.action().run();
        } catch (Throwable t) {
            log("FAIL " + s.name() + ": action threw " + t);
            t.printStackTrace();
        }
        wait = s.waitTicks();
    }

    private static void quit() {
        finished = true;
        log("DONE");
        mc().execute(() -> mc().stop());
    }

    private static ServerLevel level() {
        return mc().getSingleplayerServer().overworld();
    }

    private static ServerPlayer sp() {
        return mc().getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static void server(Runnable r) {
        mc().getSingleplayerServer().submit(r).join();
    }

    private static <T> T server(Supplier<T> r) {
        return mc().getSingleplayerServer().submit(r).join();
    }

    private static PipeBehaviourEngineeredWood serverBehaviour(BlockPos pos) {
        return level().getBlockEntity(pos) instanceof TilePipeHolder t
            && t.getPipe() != null && t.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredWood b ? b : null;
    }

    private static TilePipeHolder placePipe(BlockPos pos, ItemStack stack) {
        level().setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (level().getBlockEntity(pos) instanceof TilePipeHolder t) {
            t.onPlacedBy(sp(), stack);
            return t;
        }
        return null;
    }

    private static int chestCount() {
        return server(() -> {
            int n = 0;
            if (level().getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    n += chest.getItem(i).getCount();
                }
            }
            return n;
        });
    }

    private static void buildSteps() {
        steps.add(new Step("build", () -> server(() -> {
            BlockPos p = sp().blockPosition();
            BlockPos o = new BlockPos(p.getX(), level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()), p.getZ());
            for (int x = -4; x <= 6; x++) {
                for (int z = -3; z <= 4; z++) {
                    level().setBlock(o.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                    for (int y = 1; y <= 4; y++) {
                        level().setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            chestPos = o.offset(-2, 1, 0);
            pipePos = o.offset(-1, 1, 0);
            level().setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
            if (level().getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < 9; i++) {
                    chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                }
            }
            placePipe(pipePos, new ItemStack(EngineeredPipes.ITEM.get()));
            placePipe(o.offset(0, 1, 0), new ItemStack(BCTransportItems.PIPE_ITEM_WOOD.get()));
            placePipe(o.offset(1, 1, 0), new ItemStack(BCTransportItems.PIPE_ITEM_COBBLE.get()));
            level().setBlock(o.offset(2, 1, 0), Blocks.CHEST.defaultBlockState(), 3);
            offPipePos = o.offset(3, 1, 0);
            placePipe(offPipePos, new ItemStack(EngineeredPipes.ITEM.get()));
            placePipe(o.offset(4, 1, 0), new ItemStack(BCTransportItems.PIPE_ITEM_WOOD.get()));
            BlockPos tankPos = o.offset(-2, 1, 2);
            fluidPipePos = o.offset(-1, 1, 2);
            level().setBlock(tankPos, BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState(), 3);
            placePipe(fluidPipePos, new ItemStack(EngineeredPipes.FLUID.get()));
            placePipe(o.offset(0, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_WOOD.get()));
            placePipe(o.offset(1, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_COBBLE.get()));
            offFluidPos = o.offset(3, 1, 2);
            placePipe(offFluidPos, new ItemStack(EngineeredPipes.FLUID.get()));
            placePipe(o.offset(4, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_WOOD.get()));
            for (BlockPos q : new BlockPos[] {pipePos, o.offset(0, 1, 0), o.offset(1, 1, 0), offPipePos, o.offset(4, 1, 0),
                    fluidPipePos, o.offset(0, 1, 2), o.offset(1, 1, 2), offFluidPos, o.offset(4, 1, 2)}) {
                if (level().getBlockEntity(q) instanceof TilePipeHolder t) {
                    t.neighbourBlockChanged(level().getBlockState(q), q, false);
                }
            }
            sp().getInventory().setItem(0, new ItemStack(EngineeredPipes.ITEM.get(), 8));
            sp().getInventory().setItem(1, new ItemStack(EngineeredPipes.FLUID.get(), 8));
            sp().getInventory().setItem(2, new ItemStack(BCTransportItems.PIPE_ITEM_WOOD.get(), 8));
            sp().getInventory().setItem(3, new ItemStack(BCTransportItems.PIPE_FLUID_WOOD.get(), 8));
            sp().getAbilities().flying = true;
            sp().onUpdateAbilities();
            sp().teleportTo(level(), o.getX() - 0.5, o.getY() + 2.6, o.getZ() + 4.2, Set.of(), 180f, 35f, false);
        }), 60, "engpipe_1_world.png", () -> {
            boolean ok = server(() -> serverBehaviour(pipePos) != null && serverBehaviour(fluidPipePos) != null);
            chestBefore = chestCount();
            return (ok ? "PASS" : "FAIL") + " build: item and fluid engineered pipes placed; chest=" + chestBefore;
        }));
        steps.add(new Step("idle", () -> {}, 60, null, () -> {
            int now = chestCount();
            return (now == chestBefore ? "PASS" : "FAIL") + " off by default: chest " + chestBefore + " -> " + now + " after 3 s";
        }));
        steps.add(new Step("open gui", () -> server(() -> {
            PipeBehaviourEngineeredWood b = serverBehaviour(pipePos);
            sp().openMenu(b, buf -> buf.writeBlockPos(pipePos));
        }), 30, "engpipe_2_gui_off.png", () -> {
            boolean ok = mc().gui.screen() instanceof EngineeredPipeScreen s && !s.getMenu().isOn();
            return (ok ? "PASS" : "FAIL") + " gui opens showing OFF: screen=" + mc().gui.screen();
        }));
        steps.add(new Step("click toggle", () -> {
            if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                double x = s.mainGui.rootElement.getX() + 60 + 50;
                double y = s.mainGui.rootElement.getY() + 22 + 7;
                boolean down = s.mouseClicked(x, y, 0);
                s.mouseReleased(x, y, 0);
                log("INFO clicked toggle at " + x + "," + y + " handled=" + down);
            }
        }, 30, "engpipe_3_gui_on.png", () -> {
            boolean serverOn = server(() -> serverBehaviour(pipePos).isEnabled());
            boolean clientOn = mc().gui.screen() instanceof EngineeredPipeScreen s && s.getMenu().isOn();
            return (serverOn && clientOn ? "PASS" : "FAIL") + " button click turns it ON: server=" + serverOn + " gui=" + clientOn;
        }));
        steps.add(new Step("close and run", () -> {
            chestBefore = chestCount();
            mc().player.closeContainer();
            server(() -> sp().teleportTo(level(), pipePos.getX() - 0.2, pipePos.getY() + 2.2, pipePos.getZ() + 2.8, Set.of(), 200f, 28f, false));
        }, 200, "engpipe_4_running.png", () -> {
            int now = chestCount();
            int moved = chestBefore - now;
            // 4 redstone engines: about 2.9 items/s, so ~28 in 10 s.
            return (moved >= 20 && moved <= 36 ? "PASS" : "FAIL") + " extracting with no engines: " + moved + " items in 10 s (chest " + chestBefore + " -> " + now + ")";
        }));
        steps.add(new Step("off vs on", () -> server(() -> {
            serverBehaviour(fluidPipePos).setEnabled(true);
            sp().teleportTo(level(), pipePos.getX() + 0.5, pipePos.getY() + 1.75, pipePos.getZ() + 4.6, Set.of(), 182f, 38f, false);
        }), 40, "engpipe_7_off_vs_on.png", () -> {
            boolean itemOff = server(() -> !serverBehaviour(offPipePos).isEnabled());
            boolean itemOn = server(() -> serverBehaviour(pipePos).isEnabled());
            boolean fluidOff = server(() -> !serverBehaviour(offFluidPos).isEnabled());
            boolean fluidOn = server(() -> serverBehaviour(fluidPipePos).isEnabled());
            boolean ok = itemOff && itemOn && fluidOff && fluidOn;
            return (ok ? "PASS" : "FAIL") + " off vs on: item off=" + itemOff + " on=" + itemOn
                + " fluid off=" + fluidOff + " on=" + fluidOn;
        }));
        steps.add(new Step("reopen and turn off", () -> server(() -> {
            sp().openMenu(serverBehaviour(pipePos), buf -> buf.writeBlockPos(pipePos));
        }), 20, null, () -> {
            boolean ok = mc().gui.screen() instanceof EngineeredPipeScreen s && s.getMenu().isOn();
            if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                double x = s.mainGui.rootElement.getX() + 60 + 50;
                double y = s.mainGui.rootElement.getY() + 22 + 7;
                s.mouseClicked(x, y, 0);
                s.mouseReleased(x, y, 0);
            }
            return (ok ? "PASS" : "FAIL") + " reopened gui remembers ON";
        }));
        steps.add(new Step("off check", () -> {}, 20, null, () -> {
            boolean serverOn = server(() -> serverBehaviour(pipePos).isEnabled());
            mc().player.closeContainer();
            chestBefore = chestCount();
            return (!serverOn ? "PASS" : "FAIL") + " second click turns it OFF: server=" + serverOn;
        }));
        steps.add(new Step("stays off", () -> {}, 60, null, () -> {
            int now = chestCount();
            return (now == chestBefore ? "PASS" : "FAIL") + " stops when OFF: chest " + chestBefore + " -> " + now;
        }));
        steps.add(new Step("fluid gui", () -> server(() -> {
            sp().openMenu(serverBehaviour(fluidPipePos), buf -> buf.writeBlockPos(fluidPipePos));
        }), 30, "engpipe_5_fluid_gui.png", () -> {
            boolean ok = mc().gui.screen() instanceof EngineeredPipeScreen;
            return (ok ? "PASS" : "FAIL") + " fluid pipe gui opens";
        }));
        steps.add(new Step("bulk compare", () -> {
            mc().player.closeContainer();
            server(() -> sp().teleportTo(level(), pipePos.getX() + 0.2, pipePos.getY() + 2.15, pipePos.getZ() + 3.35, Set.of(), 195f, 32f, false));
        }, 40, "engpipe_6_bulk_compare.png", () -> "PASS bulky pipe photographed next to a regular wooden pipe"));
    }
}
