package com.chonkzilla.chonkrecipes.test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.chonkzilla.chonkrecipes.bc.EngineeredDiamondPipeMenu;
import com.chonkzilla.chonkrecipes.bc.EngineeredDiamondPipeScreen;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredDiamondWood;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.lib.update.client.UpdateWarningScreen;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client harness for the Engineered Diamond Wooden Pipe: opens the GUI, clicks the mode buttons and
 * the Extraction toggle, takes screenshots. Enabled with {@code -Dchonk.test=engdiamondclient}.
 * Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes", value = Dist.CLIENT)
public final class EngineeredDiamondPipeClientTest {
    record Step(String name, Runnable action, int waitTicks, String shot, Supplier<String> check) {}

    private static final List<Step> steps = new ArrayList<>();
    private static final List<String> results = new ArrayList<>();
    private static int stepIndex, wait, ticks, totalTicks;
    private static boolean started, finished;
    private static File dir;
    private static BlockPos pipePos, fluidPipePos, engPipePos;

    private static boolean enabled() {
        return "engdiamondclient".equals(System.getProperty("chonk.test"));
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void log(String s) {
        results.add(s);
        System.out.println("CHONKTEST ENGDIAMONDCLIENT " + s);
        try {
            File out = new File(dir, "chonk-engdiamond");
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
            if (mc.gui.overlay() == null && mc.gui.screen() instanceof UpdateWarningScreen warning) {
                warning.onClose();
                return;
            }
            if (mc.gui.screen() instanceof TitleScreen && ticks > 40) {
                started = true;
                log("boot: title screen, starting world");
                LevelSettings settings = new LevelSettings("engdiamond-test", GameType.CREATIVE,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("engdiamond-test-" + System.currentTimeMillis(), settings,
                    new WorldOptions(20261215L, false, false), WorldPresets::createTestWorldDimensions, mc.gui.screen());
                ticks = 0;
            } else if (ticks > 20 * 600) {
                log("FAIL boot: no title screen, screen=" + mc.gui.screen());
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

    private static PipeBehaviourEngineeredDiamondWood serverBehaviour(BlockPos pos) {
        return level().getBlockEntity(pos) instanceof TilePipeHolder t
            && t.getPipe() != null && t.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredDiamondWood b ? b : null;
    }

    private static void placePipe(BlockPos pos, ItemStack stack) {
        level().setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (level().getBlockEntity(pos) instanceof TilePipeHolder t) {
            t.onPlacedBy(sp(), stack);
        }
    }

    private static void click(double relX, double relY) {
        if (mc().gui.screen() instanceof EngineeredDiamondPipeScreen s) {
            double x = s.mainGui.rootElement.getX() + relX;
            double y = s.mainGui.rootElement.getY() + relY;
            boolean down = s.mouseClicked(x, y, 0);
            s.mouseReleased(x, y, 0);
            log("INFO click at " + relX + "," + relY + " handled=" + down);
        }
    }

    /** Click a filter slot with an item on the cursor to set a ghost filter. */
    private static void setGhost(int slot, ItemStack stack) {
        if (mc().gui.screen() instanceof EngineeredDiamondPipeScreen s) {
            EngineeredDiamondPipeMenu menu = s.getMenu();
            menu.setCarried(stack);
            double x = s.mainGui.rootElement.getX() + EngineeredDiamondPipeMenu.FILTER_X + (slot % 9) * 18 + 8;
            double y = s.mainGui.rootElement.getY() + EngineeredDiamondPipeMenu.FILTER_Y + (slot / 9) * 18 + 8;
            s.mouseClicked(x, y, 0);
            s.mouseReleased(x, y, 0);
            menu.setCarried(ItemStack.EMPTY);
        }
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
            level().setBlock(o.offset(-2, 1, 0), Blocks.CHEST.defaultBlockState(), 3);
            pipePos = o.offset(-1, 1, 0);
            placePipe(pipePos, new ItemStack(EngineeredPipes.DIAMOND_ITEM.get()));
            placePipe(o.offset(0, 1, 0), new ItemStack(BCTransportItems.PIPE_ITEM_WOOD.get()));
            engPipePos = o.offset(1, 1, 0);
            placePipe(engPipePos, new ItemStack(EngineeredPipes.ITEM.get()));
            placePipe(o.offset(2, 1, 0), new ItemStack(BCTransportItems.PIPE_ITEM_DIAWOOD.get()));
            level().setBlock(o.offset(3, 1, 0), Blocks.CHEST.defaultBlockState(), 3);

            level().setBlock(o.offset(-2, 1, 2), BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState(), 3);
            fluidPipePos = o.offset(-1, 1, 2);
            placePipe(fluidPipePos, new ItemStack(EngineeredPipes.DIAMOND_FLUID.get()));
            placePipe(o.offset(0, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_WOOD.get()));
            placePipe(o.offset(1, 1, 2), new ItemStack(EngineeredPipes.FLUID.get()));
            placePipe(o.offset(2, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_DIAWOOD.get()));
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-2, 1, 0), o.offset(3, 1, 2))) {
                if (level().getBlockEntity(q) instanceof TilePipeHolder t) {
                    t.neighbourBlockChanged(level().getBlockState(q), q, false);
                }
            }
            sp().getInventory().setItem(0, new ItemStack(EngineeredPipes.DIAMOND_ITEM.get(), 8));
            sp().getInventory().setItem(1, new ItemStack(EngineeredPipes.DIAMOND_FLUID.get(), 8));
            sp().getInventory().setItem(2, new ItemStack(EngineeredPipes.ITEM.get(), 8));
            sp().getAbilities().flying = true;
            sp().onUpdateAbilities();
            sp().teleportTo(level(), o.getX() + 0.5, o.getY() + 2.4, o.getZ() + 4.4, Set.of(), 180f, 32f, false);
        }), 60, "engdiamond_1_pipes_off.png", () -> {
            boolean ok = server(() -> serverBehaviour(pipePos) != null && serverBehaviour(fluidPipePos) != null);
            return (ok ? "PASS" : "FAIL") + " build: item and fluid engineered diamond pipes placed";
        }));
        steps.add(new Step("turn on for photo", () -> server(() -> {
            serverBehaviour(pipePos).setEnabled(true);
            serverBehaviour(fluidPipePos).setEnabled(true);
        }), 30, "engdiamond_2_pipes_on.png", () -> "INFO pipes ON photographed"));
        steps.add(new Step("open gui", () -> server(() -> {
            serverBehaviour(pipePos).setEnabled(false);
            sp().openMenu(serverBehaviour(pipePos), buf -> buf.writeBlockPos(pipePos));
        }), 30, "engdiamond_3_gui_empty.png", () -> {
            boolean ok = mc().gui.screen() instanceof EngineeredDiamondPipeScreen s && !s.getMenu().isOn();
            return (ok ? "PASS" : "FAIL") + " item gui opens showing OFF: screen=" + mc().gui.screen();
        }));
        steps.add(new Step("set filters", () -> {
            ItemStack[] items = {new ItemStack(Items.COBBLESTONE), new ItemStack(Items.DIRT), new ItemStack(Items.OAK_LOG),
                new ItemStack(Items.IRON_INGOT), new ItemStack(Items.DIAMOND)};
            int[] slots = {0, 3, 8, 12, 17};
            for (int i = 0; i < slots.length; i++) {
                setGhost(slots[i], items[i]);
            }
        }, 30, "engdiamond_4_gui_filters.png", () -> {
            String s = server(() -> {
                var f = serverBehaviour(pipePos).filters;
                return f.getStackInSlot(0) + " " + f.getStackInSlot(3) + " " + f.getStackInSlot(8) + " " + f.getStackInSlot(12) + " " + f.getStackInSlot(17);
            });
            boolean ok = !s.contains(" 0 ") && server(() -> !serverBehaviour(pipePos).filters.getStackInSlot(12).isEmpty()
                && !serverBehaviour(pipePos).filters.getStackInSlot(17).isEmpty() && !serverBehaviour(pipePos).filters.getStackInSlot(0).isEmpty());
            return (ok ? "PASS" : "FAIL") + " ghost filters set in both rows: " + s;
        }));
        String[] modeNames = {"whitelist", "blacklist", "round robin skipping", "round robin blocking"};
        for (int m = 1; m < 4; m++) {
            final int mode = m;
            steps.add(new Step("mode " + m, () -> click(7 + 18 * mode + 9, 59 + 9), 20,
                "engdiamond_" + (4 + m) + "_gui_mode_" + m + ".png", () -> {
                    int serverMode = server(() -> serverBehaviour(pipePos).filterMode.ordinal());
                    int guiMode = mc().gui.screen() instanceof EngineeredDiamondPipeScreen s ? s.getMenu().getMode().ordinal() : -1;
                    return (serverMode == mode && guiMode == mode ? "PASS" : "FAIL") + " mode button " + mode + " (" + modeNames[mode]
                        + "): server=" + serverMode + " gui=" + guiMode;
                }));
        }
        steps.add(new Step("toggle on", () -> click(175 / 2.0, 82 + 7), 20, "engdiamond_8_gui_on.png", () -> {
            boolean serverOn = server(() -> serverBehaviour(pipePos).isEnabled());
            boolean guiOn = mc().gui.screen() instanceof EngineeredDiamondPipeScreen s && s.getMenu().isOn();
            return (serverOn && guiOn ? "PASS" : "FAIL") + " Extraction button turns it ON: server=" + serverOn + " gui=" + guiOn;
        }));
        steps.add(new Step("toggle off", () -> click(175 / 2.0, 82 + 7), 20, null, () -> {
            boolean serverOn = server(() -> serverBehaviour(pipePos).isEnabled());
            mc().player.closeContainer();
            return (!serverOn ? "PASS" : "FAIL") + " second click turns it OFF: server=" + serverOn;
        }));
        steps.add(new Step("fluid gui", () -> server(() -> {
            PipeBehaviourEngineeredDiamondWood b = serverBehaviour(fluidPipePos);
            b.filters.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
            b.filters.setStackInSlot(13, new ItemStack(Items.LAVA_BUCKET));
            b.setFilterMode(PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN);
            sp().openMenu(b, buf -> buf.writeBlockPos(fluidPipePos));
        }), 30, "engdiamond_9_fluid_gui.png", () -> {
            boolean ok = mc().gui.screen() instanceof EngineeredDiamondPipeScreen s
                && s.getMenu().getMode() == PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN;
            mc().player.closeContainer();
            return (ok ? "PASS" : "FAIL") + " fluid pipe gui opens in round robin";
        }));
        steps.add(new Step("hotbar", () -> server(() -> {
            sp().teleportTo(level(), pipePos.getX() + 0.8, pipePos.getY() + 1.6, pipePos.getZ() + 3.2, Set.of(), 190f, 30f, false);
        }), 40, "engdiamond_10_pipes_closeup.png", () -> "INFO close-up photographed"));
    }
}
