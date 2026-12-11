package com.chonkzilla.chonkrecipes.test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeScreen;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredWood;

import buildcraft.lib.update.client.UpdateWarningScreen;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client half of the multiplayer Engineered Pipe harness: joins a dedicated server, then does what a
 * survival player does: right-click the pipe with an empty hand, click the toggle with a real OS
 * mouse event, and right-click with wrenches. Enabled with {@code -Dchonk.test=engpipemp}.
 * Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes", value = Dist.CLIENT)
public final class EngineeredPipeMpClientTest {
    record Step(String name, Runnable action, int waitTicks, String shot, Supplier<String> check) {}

    private static final BlockPos PIPE = EngineeredPipeMpServerTest.PIPE;
    private static final List<Step> steps = new ArrayList<>();
    private static final List<String> results = new ArrayList<>();
    private static int stepIndex, wait, ticks, totalTicks;
    private static boolean started, finished, built;
    private static File dir;
    private static Direction before;
    private static boolean lastBefore;
    private static double pressX, pressY;
    private static BlockPos target = PIPE;

    private static boolean enabled() {
        return "engpipemp".equals(System.getProperty("chonk.test"));
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void log(String s) {
        results.add(s);
        System.out.println("CHONKTEST ENGPIPEMP CLIENT " + s);
        try {
            File out = new File(dir, "chonk-engpipe-mp");
            out.mkdirs();
            Files.write(new File(out, "results.txt").toPath(), results);
        } catch (Exception ignored) {
        }
    }

    private static PipeBehaviourEngineeredWood behaviour() {
        return mc().level != null && mc().level.getBlockEntity(target) instanceof TilePipeHolder t
            && t.getPipe() != null && t.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredWood b ? b : null;
    }

    private static InteractionResult rightClick(int hotbar) {
        mc().player.getInventory().setSelectedSlot(hotbar);
        Vec3 c = new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5).relative(Direction.SOUTH, 0.3);
        return mc().gameMode.useItemOn(mc().player, InteractionHand.MAIN_HAND, new BlockHitResult(c, Direction.SOUTH, target, false));
    }

    private static String osClick(double guiX, double guiY) {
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
            String[] ids = out.split("\\s+");
            if (out.isEmpty()) {
                return "no X window found";
            }
            String win = ids[ids.length - 1];
            ProcessBuilder click = new ProcessBuilder("xdotool", "mousemove", "--window", win, String.valueOf(px), String.valueOf(py), "click", "1");
            click.environment().put("DISPLAY", display);
            int rc = click.start().waitFor();
            return "xdotool win=" + win + " px=" + px + "," + py + " scale=" + scale + " rc=" + rc;
        } catch (Exception e) {
            return "xdotool failed " + e;
        }
    }

    /** Human-style click: move, wait, press, hold, release. */
    private static String humanClick(double guiX, double guiY, int holdMs) {
        try {
            double scale = mc().getWindow().getGuiScale();
            int px = (int) Math.round(guiX * scale);
            int py = (int) Math.round(guiY * scale);
            String display = System.getenv("DISPLAY");
            String[][] cmds = {
                {"xdotool", "mousemove", String.valueOf(px - 40), String.valueOf(py - 10)},
                {"xdotool", "mousemove_relative", "--sync", "20", "5"},
                {"xdotool", "mousemove", String.valueOf(px), String.valueOf(py)},
                {"sleep", "0.3"},
                {"xdotool", "mousedown", "1"},
                {"sleep", String.valueOf(holdMs / 1000.0)},
                {"xdotool", "mouseup", "1"}};
            ProcessBuilder find = new ProcessBuilder("xdotool", "search", "--onlyvisible", "--pid", String.valueOf(ProcessHandle.current().pid()));
            find.environment().put("DISPLAY", display);
            Process fp = find.start();
            String out = new String(fp.getInputStream().readAllBytes()).trim();
            fp.waitFor();
            String[] ids = out.split("\\s+");
            String win = ids[ids.length - 1];
            for (String[] c : cmds) {
                ProcessBuilder pb = new ProcessBuilder(c);
                pb.environment().put("DISPLAY", display);
                if (c[0].equals("xdotool") && c[1].equals("mousemove")) {
                    pb = new ProcessBuilder("xdotool", "mousemove", "--window", win, c[2], c[3]);
                    pb.environment().put("DISPLAY", display);
                }
                pb.start().waitFor();
            }
            return "humanClick win=" + win + " px=" + px + "," + py + " hold=" + holdMs;
        } catch (Exception e) {
            return "humanClick failed " + e;
        }
    }

    private static boolean guiOn() {
        return mc().gui.screen() instanceof EngineeredPipeScreen s && s.getMenu().isOn();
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
        if (mc.gui.overlay() == null && mc.gui.screen() instanceof UpdateWarningScreen warning) {
            warning.onClose();
            return;
        }
        if (!started) {
            if (mc.player != null && mc.level != null) {
                started = true;
                ticks = 0;
                log("joined server, singleplayer=" + (mc.getSingleplayerServer() != null));
            } else if (ticks > 20 * 400) {
                log("FAIL never joined");
                quit();
            }
            return;
        }
        if (!built) {
            if (ticks < 260 || (behaviour() == null && ticks < 300)) {
                return;
            }
            built = true;
            net.minecraft.world.level.block.entity.BlockEntity be = mc().level.getBlockEntity(PIPE);
            log("DIAG client block=" + mc().level.getBlockState(PIPE).getBlock() + " be=" + (be == null ? null : be.getClass().getName())
                + " pipe=" + (be instanceof TilePipeHolder t ? (t.getPipe() == null ? "null" : t.getPipe().getDefinition().identifier + " behaviour=" + (t.getPipe().getBehaviour() == null ? null : t.getPipe().getBehaviour().getClass().getSimpleName())) : "n/a")
                + " playerPos=" + mc().player.blockPosition());
            log((behaviour() != null ? "PASS" : "FAIL") + " pipe synced to client, behaviour=" + (behaviour() == null ? null : behaviour().getClass().getSimpleName()));
            buildSteps();
        }
        if (++totalTicks > 20 * 300) {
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

    private static void buildSteps() {
        steps.add(new Step("right-click empty hand", () ->
            System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO useItemOn -> " + rightClick(8)),
            30, "engpipemp_1_gui.png", () -> {
                boolean ok = mc().gui.screen() instanceof EngineeredPipeScreen;
                return (ok ? "PASS" : "FAIL") + " right-click opens the engineered gui over multiplayer, screen=" + mc().gui.screen()
                    + " gui_on=" + guiOn();
            }));
        steps.add(new Step("OS click on toggle", () -> {
            if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO " + osClick(s.mainGui.rootElement.getX() + 110, s.mainGui.rootElement.getY() + 29));
            }
        }, 60, "engpipemp_2_after_click.png", () -> {
            boolean on = guiOn();
            boolean clientBeh = behaviour() != null && behaviour().isEnabled();
            return (on ? "PASS" : "FAIL") + " OS click turns ON (server-confirmed): gui_on=" + on + " client_behaviour=" + clientBeh;
        }));
        steps.add(new Step("OS click again", () -> {
            if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO " + osClick(s.mainGui.rootElement.getX() + 110, s.mainGui.rootElement.getY() + 29));
            }
        }, 60, null, () -> {
            boolean on = guiOn();
            if (mc().player != null) {
                mc().player.closeContainer();
            }
            return (!on ? "PASS" : "FAIL") + " second OS click turns OFF: gui_on=" + on;
        }));
        for (int round = 0; round < 2; round++) {
            final boolean expectOn = round == 0;
            steps.add(new Step("human click " + (expectOn ? "on" : "off"), () -> {
                if (!(mc().gui.screen() instanceof EngineeredPipeScreen)) {
                    System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO reopen: " + rightClick(8));
                }
            }, 25, null, null));
            steps.add(new Step("human click do " + (expectOn ? "on" : "off"), () -> {
                if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                    System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO " + humanClick(s.mainGui.rootElement.getX() + 110, s.mainGui.rootElement.getY() + 29, 180));
                }
            }, 60, null, () -> {
                boolean on = guiOn();
                return (on == expectOn ? "PASS" : "FAIL") + " human-style click (180 ms hold) -> expect " + (expectOn ? "ON" : "OFF") + ", gui_on=" + on;
            }));
        }
        // Click as a real client at normal frame rates sees it: press, at least one client tick, then release.
        for (int k = 0; k < 2; k++) {
            final boolean wantOn = k == 0;
            steps.add(new Step("tick-separated press " + k, () -> {
                if (!(mc().gui.screen() instanceof EngineeredPipeScreen)) {
                    System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO reopen: " + rightClick(8));
                }
            }, 25, null, null));
            steps.add(new Step("tick-separated press do " + k, () -> {
                if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                    lastBefore = guiOn();
                    double x = s.mainGui.rootElement.getX() + 110;
                    double y = s.mainGui.rootElement.getY() + 29;
                    s.mouseClicked(x, y, 0);
                    pressX = x;
                    pressY = y;
                }
            }, 4, null, null));
            steps.add(new Step("tick-separated release " + k, () -> {
                if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                    s.mouseReleased(pressX, pressY, 0);
                }
            }, 40, null, () -> (guiOn() == wantOn ? "PASS" : "FAIL") + " tick-separated press/release (>=4 ticks) toggles " + (wantOn ? "ON" : "OFF")
                + ", before=" + lastBefore + " after=" + guiOn()));
            steps.add(new Step("client faces " + k, () -> {}, 2, null, () -> texResult("main pipe " + (wantOn ? "ON" : "OFF"), wantOn)));
        }
        steps.add(new Step("close", () -> mc().player.closeContainer(), 10, null, null));
        BlockPos[] extra = {EngineeredPipeMpServerTest.LONE_ITEM, EngineeredPipeMpServerTest.FLUID_TANK};
        String[] extraNames = {"lone item pipe", "fluid pipe at tank"};
        for (int e = 0; e < extra.length; e++) {
            final BlockPos pos = extra[e];
            final String nm = extraNames[e];
            steps.add(new Step("retarget " + nm, () -> {
                target = pos;
                System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO " + nm + " behaviour=" + (behaviour() != null) + " open -> " + rightClick(8));
            }, 30, null, () -> (mc().gui.screen() instanceof EngineeredPipeScreen ? "PASS" : "FAIL") + " " + nm + " gui opens"));
            steps.add(new Step("click " + nm, () -> {
                if (mc().gui.screen() instanceof EngineeredPipeScreen s) {
                    lastBefore = guiOn();
                    osClick(s.mainGui.rootElement.getX() + 110, s.mainGui.rootElement.getY() + 29);
                }
            }, 60, null, () -> (guiOn() != lastBefore ? "PASS" : "FAIL") + " " + nm + " toggles, before=" + lastBefore + " after=" + guiOn()));
            steps.add(new Step("client faces " + nm, () -> {}, 2, null, () -> texResult(nm + " ON", true)));
            steps.add(new Step("close " + nm, () -> mc().player.closeContainer(), 10, null, null));
        }
        steps.add(new Step("retarget main", () -> target = PIPE, 5, null, null));
        String[] names = {"chonk_wrench", "ic2r_wrench", "bc_wrench"};
        for (int w = 0; w < names.length; w++) {
            final int slot = w;
            final String name = names[w];
            steps.add(new Step("wrench " + name, () -> {
                before = behaviour().getCurrentDir();
                System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO wrench " + name + " -> " + rightClick(slot));
            }, 30, null, () -> {
                Direction after = behaviour().getCurrentDir();
                boolean opened = mc().gui.screen() instanceof EngineeredPipeScreen;
                if (opened) {
                    mc().player.closeContainer();
                }
                return (after != before ? "PASS" : "FAIL") + " wrench " + name + " rotates facing: " + before + " -> " + after
                    + (opened ? " (gui opened instead)" : "");
            }));
        }
        // Extraction-side ring over multiplayer: turn the main pipe ON, then rotate it with a wrench; the
        // client must show the marker on exactly the new extraction face.
        steps.add(new Step("marker: open", () -> {
            if (!(mc().gui.screen() instanceof EngineeredPipeScreen)) {
                rightClick(8);
            }
        }, 25, null, null));
        steps.add(new Step("marker: turn on", () -> {
            if (mc().gui.screen() instanceof EngineeredPipeScreen s && !guiOn()) {
                osClick(s.mainGui.rootElement.getX() + 110, s.mainGui.rootElement.getY() + 29);
            }
        }, 60, null, () -> {
            mc().player.closeContainer();
            return texResult("main pipe ON again", true);
        }));
        steps.add(new Step("marker: wrench", () -> {
            before = behaviour().getCurrentDir();
            lastBefore = false;
            System.out.println("CHONKTEST ENGPIPEMP CLIENT INFO marker wrench -> " + rightClick(0));
        }, 40, "engpipemp_3_marker_after_wrench.png", () -> {
            Direction after = behaviour().getCurrentDir();
            if (mc().gui.screen() instanceof EngineeredPipeScreen) {
                mc().player.closeContainer();
            }
            String t = texResult("after wrench " + before + " -> " + after, true);
            return (after != before && t.startsWith("PASS") ? "PASS" : "FAIL") + " marker follows wrench rotation: " + before + " -> " + after + " / " + t;
        }));
    }

    private static String texResult(String what, boolean expectOn) {
        PipeBehaviourEngineeredWood b = behaviour();
        if (b == null) {
            return "FAIL " + what + ": no client behaviour";
        }
        String bad = EngineeredPipeTexCheck.verify(b, expectOn);
        return (bad == null && b.isEnabled() == expectOn ? "PASS" : "FAIL") + " client extraction-side ring, " + what + ": "
            + (bad == null ? "" : bad + " ") + EngineeredPipeTexCheck.describe(b);
    }
}
