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
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.client.gui.screens.Screen;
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
    private static BlockPos pipePos, fluidPipePos, engPipePos, bcDiaWoodItemPos, bcDiaFluidPos;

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
            bcDiaWoodItemPos = o.offset(2, 1, 0);
            placePipe(bcDiaWoodItemPos, new ItemStack(BCTransportItems.PIPE_ITEM_DIAWOOD.get()));
            level().setBlock(o.offset(3, 1, 0), Blocks.CHEST.defaultBlockState(), 3);

            level().setBlock(o.offset(-2, 1, 2), BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState(), 3);
            fluidPipePos = o.offset(-1, 1, 2);
            placePipe(fluidPipePos, new ItemStack(EngineeredPipes.DIAMOND_FLUID.get()));
            placePipe(o.offset(0, 1, 2), new ItemStack(BCTransportItems.PIPE_FLUID_WOOD.get()));
            placePipe(o.offset(1, 1, 2), new ItemStack(EngineeredPipes.FLUID.get()));
            bcDiaFluidPos = o.offset(2, 1, 2);
            placePipe(bcDiaFluidPos, new ItemStack(BCTransportItems.PIPE_FLUID_DIAWOOD.get()));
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
        // TC-138 checks: tooltip line breaks, and JEI ghost dragging (when JEI is in the run's mods folder).
        steps.add(new Step("tooltip lines", () -> {
            for (String id : new String[] {"engineered_wood_item", "engineered_wood_fluid", "engineered_diamond_wood_item", "engineered_diamond_wood_fluid"}) {
                String tip = net.minecraft.locale.Language.getInstance().getOrDefault("tip.pipe.chonk_recipes." + id);
                var lines = com.chonkzilla.chonkrecipes.client.TooltipLineBreaks.splitLines(net.minecraft.network.chat.Component.literal(tip));
                StringBuilder sb = new StringBuilder();
                for (var l : lines) sb.append(" [").append(l.getString()).append("]");
                log((tip.contains("\n") && lines.size() >= 3 ? "PASS" : "FAIL") + " tooltip " + id + " lines=" + lines.size() + sb);
            }
        }, 2, null, null));
        steps.add(new Step("inventory tooltips", () -> server(() -> {
            sp().getInventory().setItem(0, new ItemStack(EngineeredPipes.DIAMOND_ITEM.get()));
            sp().getInventory().setItem(1, new ItemStack(EngineeredPipes.DIAMOND_FLUID.get()));
            sp().getInventory().setItem(2, new ItemStack(EngineeredPipes.ITEM.get()));
            sp().getInventory().setItem(3, new ItemStack(EngineeredPipes.FLUID.get()));
        }), 5, null, null));
        steps.add(new Step("open inventory", () -> mc().gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player)), 20, null, () ->
            "INFO inventory screen=" + mc().gui.screen()));
        String[] tipIds = {"engineered_diamond_wood_item", "engineered_diamond_wood_fluid", "engineered_wood_item", "engineered_wood_fluid"};
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            steps.add(new Step("hover hotbar " + i, () -> {
                if (mc().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> scr) {
                    // survival inventory: hotbar slots are the last 9 slots
                    var menu = scr.getMenu();
                    net.minecraft.world.inventory.Slot target = null;
                    for (var sl : menu.slots) {
                        if (sl.container == mc().player.getInventory() && sl.getContainerSlot() == slot) target = sl;
                    }
                    if (target != null) {
                        osMove(scr.getLeftPos() + target.x + 8, scr.getTopPos() + target.y + 8);
                    }
                }
            }, 20, "tc138_tooltip_" + tipIds[i] + ".png", () -> "INFO tooltip photographed for " + tipIds[slot]));
        }

        steps.add(new Step("close inventory", () -> mc().player.closeContainer(), 10, null, null));
        jeiGhostSteps("jei_engdiamond_item", () -> serverBehaviour(pipePos), pipePos, new ItemStack(Items.GOLD_INGOT), null, 4);
        jeiGhostSteps("jei_engdiamond_fluid", () -> serverBehaviour(fluidPipePos), fluidPipePos, new ItemStack(Items.WATER_BUCKET), Fluids.LAVA, 6);
        jeiGhostSteps("jei_bc_diamond_wood_item", () -> bcBehaviour(bcDiaWoodItemPos), bcDiaWoodItemPos, new ItemStack(Items.EMERALD), null, 3);
        jeiGhostSteps("jei_bc_diamond_fluid", () -> bcBehaviour(bcDiaFluidPos), bcDiaFluidPos, new ItemStack(Items.WATER_BUCKET), Fluids.LAVA, 2);
        steps.add(new Step("hotbar", () -> server(() -> {
            sp().teleportTo(level(), pipePos.getX() + 0.8, pipePos.getY() + 1.6, pipePos.getZ() + 3.2, Set.of(), 190f, 30f, false);
        }), 40, "engdiamond_10_pipes_closeup.png", () -> "INFO close-up photographed"));
    }

    private static String osMove(double guiX, double guiY) {
        try {
            double scale = mc().getWindow().getGuiScale();
            int px = (int) Math.round(guiX * scale);
            int py = (int) Math.round(guiY * scale);
            String display = System.getenv("DISPLAY");
            ProcessBuilder find = new ProcessBuilder("xdotool", "search", "--onlyvisible", "--pid", String.valueOf(ProcessHandle.current().pid()));
            find.environment().put("DISPLAY", display);
            Process fp = find.start();
            String out = new String(fp.getInputStream().readAllBytes()).trim();
            fp.waitFor();
            String win = out.isEmpty() ? null : out.split("\s+")[out.split("\s+").length - 1];
            if (win == null) {
                log("INFO no X window found");
                return "no window";
            }
            for (int[] d : new int[][] {{5, 5}, {0, 0}}) {
                ProcessBuilder mv = new ProcessBuilder("xdotool", "mousemove", "--window", win, String.valueOf(px + d[0]), String.valueOf(py + d[1]));
                mv.environment().put("DISPLAY", display);
                mv.start().waitFor();
                Thread.sleep(100);
            }
            return "moved";
        } catch (Exception e) {
            log("INFO xdotool failed " + e);
            return "failed";
        }
    }

    /** Drives JEI's registered ghost handler for the open screen the way JEI does on a drop. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String jeiGhostChecks() {
        try {
            Class.forName("mezz.jei.api.runtime.IJeiRuntime");
        } catch (ClassNotFoundException e) {
            return "SKIP jei not installed";
        }
        StringBuilder out = new StringBuilder();
        try {
            Object runtime = Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
            Object screenHelper = runtime.getClass().getMethod("getScreenHelper").invoke(runtime);
            out.append("runtime=").append(runtime != null).append(' ');
        } catch (Throwable t) {
            out.append("runtime lookup: ").append(t).append(' ');
        }
        return "INFO jei " + out;
    }

    private static Object bcBehaviour(BlockPos pos) {
        return level().getBlockEntity(pos) instanceof TilePipeHolder t && t.getPipe() != null ? t.getPipe().getBehaviour() : null;
    }

    private static ItemStack filterAt(Object behaviour, int index) {
        try {
            Object filters = behaviour.getClass().getField("filters").get(behaviour);
            return (ItemStack) filters.getClass().getMethod("getStackInSlot", int.class).invoke(filters, index);
        } catch (Exception e) {
            return ItemStack.EMPTY;
        }
    }

    private static int jeiTargets = -1;
    private static String jeiInfo = "";

    /** Uses the ghost handlers JEI registered for the open screen, exactly as JEI does when an ingredient is dropped. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void jeiDrop(Object ingredient, boolean fluidIngredient, int handlerIndex) {
        jeiTargets = -1;
        jeiInfo = "";
        try {
            if (net.neoforged.fml.ModList.get().isLoaded("jei") == false) {
                jeiInfo = "jei not installed";
                return;
            }
            Object runtime = Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
            Object screenHelper = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getScreenHelper").invoke(runtime);
            Object ingredientManager = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getIngredientManager").invoke(runtime);
            Object type = fluidIngredient
                ? Class.forName("mezz.jei.api.neoforge.NeoForgeTypes").getField("FLUID_STACK").get(null)
                : Class.forName("mezz.jei.api.constants.VanillaTypes").getField("ITEM_STACK").get(null);
            Object value = fluidIngredient ? new FluidStack((net.minecraft.world.level.material.Fluid) ingredient, 1000) : ingredient;
            java.util.Optional typedOpt = (java.util.Optional) ingredientManager.getClass()
                .getMethod("createTypedIngredient", Class.forName("mezz.jei.api.ingredients.IIngredientType"), Object.class)
                .invoke(ingredientManager, type, value);
            if (typedOpt.isEmpty()) {
                jeiInfo = "no typed ingredient";
                return;
            }
            Object typed = typedOpt.get();
            Screen screen = mc().gui.screen();
            java.util.List handlers = (java.util.List) Class.forName("mezz.jei.api.runtime.IScreenHelper")
                .getMethod("getGhostIngredientHandlers", Screen.class).invoke(screenHelper, screen);
            jeiInfo = "screen=" + screen.getClass().getSimpleName() + " handlers=" + handlers.size();
            if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> containerScreen)) {
                return;
            }
            net.minecraft.world.inventory.Slot target = null;
            for (var sl : containerScreen.getMenu().slots) {
                if (sl instanceof buildcraft.lib.gui.slot.SlotPhantom ph && ph.handlerIndex == handlerIndex) target = sl;
            }
            int count = 0;
            for (Object h : handlers) {
                java.util.List targets = (java.util.List) ((mezz.jei.api.gui.handlers.IGhostIngredientHandler) h).getTargetsTyped(screen, (mezz.jei.api.ingredients.ITypedIngredient) typed, true);
                count += targets.size();
                for (Object t : targets) {
                    mezz.jei.api.gui.handlers.IGhostIngredientHandler.Target tt = (mezz.jei.api.gui.handlers.IGhostIngredientHandler.Target) t;
                    net.minecraft.client.renderer.Rect2i area = tt.getArea();
                    if (target != null && area.getX() == containerScreen.getLeftPos() + target.x && area.getY() == containerScreen.getTopPos() + target.y) {
                        tt.accept(fluidIngredient ? ((mezz.jei.api.ingredients.ITypedIngredient) typed).getIngredient() : ((mezz.jei.api.ingredients.ITypedIngredient) typed).getIngredient());
                        jeiInfo += " dropped on handlerIndex " + handlerIndex + " at " + area.getX() + "," + area.getY();
                    }
                }
            }
            jeiTargets = count;
        } catch (Throwable t) {
            jeiInfo += " threw " + t;
            t.printStackTrace();
        }
    }

    private static void jeiGhostSteps(String name, Supplier<Object> behaviour, BlockPos pos, ItemStack item, net.minecraft.world.level.material.Fluid fluid, int handlerIndex) {
        steps.add(new Step(name + " open", () -> server(() -> {
            Object b = behaviour.get();
            sp().openMenu((net.minecraft.world.MenuProvider) b, buf -> buf.writeBlockPos(pos));
        }), 30, null, () -> "INFO " + name + " screen=" + mc().gui.screen()));
        steps.add(new Step(name + " item drop", () -> jeiDrop(item, false, handlerIndex), 20, name + "_item.png", () -> {
            if (jeiInfo.contains("not installed")) return "SKIP " + name + " item: " + jeiInfo;
            ItemStack stored = server(() -> filterAt(behaviour.get(), handlerIndex));
            boolean ok = jeiTargets > 0 && ItemStack.isSameItem(stored, item);
            return (ok ? "PASS" : "FAIL") + " " + name + " JEI ghost item drop: targets=" + jeiTargets + " stored=" + stored + " " + jeiInfo;
        }));
        if (fluid != null) {
            steps.add(new Step(name + " fluid drop", () -> jeiDrop(fluid, true, handlerIndex + 1), 20, name + "_fluid.png", () -> {
                if (jeiInfo.contains("not installed")) return "SKIP " + name + " fluid: " + jeiInfo;
                ItemStack stored = server(() -> filterAt(behaviour.get(), handlerIndex + 1));
                ItemStack bucket = fluid.getBucket() == null ? ItemStack.EMPTY : new ItemStack(fluid.getBucket());
                boolean ok = jeiTargets > 0 && !bucket.isEmpty() && ItemStack.isSameItem(stored, bucket);
                return (ok ? "PASS" : "FAIL") + " " + name + " JEI ghost fluid drop: targets=" + jeiTargets + " stored=" + stored + " expected=" + bucket + " " + jeiInfo;
            }));
        } else {
            steps.add(new Step(name + " fluid refused", () -> jeiDrop(Fluids.WATER, true, handlerIndex + 1), 20, null, () -> {
                if (jeiInfo.contains("not installed")) return "SKIP " + name + " fluid: " + jeiInfo;
                return (jeiTargets == 0 ? "PASS" : "FAIL") + " " + name + " JEI offers no fluid targets on an item pipe: targets=" + jeiTargets + " " + jeiInfo;
            }));
        }
        steps.add(new Step(name + " close", () -> mc().player.closeContainer(), 10, null, null));
    }
}
