package com.chonkzilla.chonkrecipes.test;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.chonkzilla.chonkrecipes.client.SolarPanelScreen;
import com.chonkzilla.chonkrecipes.solar.SolarPanelBlockEntity;
import com.chonkzilla.chonkrecipes.solar.SolarPanelTier;
import com.chonkzilla.chonkrecipes.solar.SolarPanels;

import me.kenny.ic2r.api.tile.IWrenchAble;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client harness for the solar panels: the four panels in the world, their windows by day,
 * night, rain and under a roof, and (when JEI is in the run's mods folder) the JEI recipe
 * pages. Enabled with {@code -Dchonk.test=solarclient}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes", value = Dist.CLIENT)
public final class SolarPanelClientTest {
    record Step(String name, Runnable action, int waitTicks, String shot, Supplier<String> check) {}

    private static final List<Step> steps = new ArrayList<>();
    private static final List<String> results = new ArrayList<>();
    private static int stepIndex, wait, ticks, totalTicks;
    private static boolean started, finished;
    private static File dir;
    private static final BlockPos[] panels = new BlockPos[4];
    private static BlockPos roofed, lone, origin;

    private static boolean enabled() {
        return "solarclient".equals(System.getProperty("chonk.test"));
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void log(String s) {
        results.add(s);
        System.out.println("CHONKTEST SOLARCLIENT " + s);
        try {
            File out = new File(dir, "chonk-solar");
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
            if (mc.gui.overlay() == null && mc.gui.screen() instanceof TitleScreen && ticks > 40) {
                started = true;
                log("boot: title screen, starting world");
                LevelSettings settings = new LevelSettings("solar-test", GameType.CREATIVE,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("solar-test-" + System.currentTimeMillis(), settings,
                    new WorldOptions(20261208L, false, false), WorldPresets::createTestWorldDimensions, mc.gui.screen());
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

    private static void cmd(String command) {
        server(() -> mc().getSingleplayerServer().getCommands().performPrefixedCommand(
            mc().getSingleplayerServer().createCommandSourceStack().withSuppressedOutput(), command));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(h -> h.value()).orElseThrow();
    }

    private static void open(BlockPos pos) {
        server(() -> {
            sp().closeContainer();
            if (level().getBlockEntity(pos) instanceof SolarPanelBlockEntity be) {
                sp().openMenu(be);
            }
        });
    }

    private static Supplier<String> guiCheck(String name, int output, int status) {
        return () -> {
            if (!(mc().gui.screen() instanceof SolarPanelScreen screen)) {
                return "FAIL " + name + ": screen=" + mc().gui.screen();
            }
            int o = screen.getMenu().output();
            int s = screen.getMenu().status();
            return (o == output && s == status ? "PASS " : "FAIL ") + name + ": output=" + o + " status=" + s + " stored=" + screen.getMenu().stored();
        };
    }

    /** Opens JEI's recipe page for the item through JEI's public runtime API (reflection: JEI is not a compile dependency). */
    private static boolean showJei(ItemStack stack) {
        try {
            Object runtime = Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
            Class<?> runtimeApi = Class.forName("mezz.jei.api.runtime.IJeiRuntime");
            Object helpers = runtimeApi.getMethod("getJeiHelpers").invoke(runtime);
            Object focusFactory = Class.forName("mezz.jei.api.helpers.IJeiHelpers").getMethod("getFocusFactory").invoke(helpers);
            Class<?> role = Class.forName("mezz.jei.api.recipe.RecipeIngredientRole");
            Class<?> type = Class.forName("mezz.jei.api.ingredients.IIngredientType");
            Object itemStackType = Class.forName("mezz.jei.api.constants.VanillaTypes").getField("ITEM_STACK").get(null);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object output = Enum.valueOf((Class) role, "OUTPUT");
            Method createFocus = Class.forName("mezz.jei.api.recipe.IFocusFactory").getMethod("createFocus", role, type, Object.class);
            Object focus = createFocus.invoke(focusFactory, output, itemStackType, stack);
            Object gui = runtimeApi.getMethod("getRecipesGui").invoke(runtime);
            Class.forName("mezz.jei.api.runtime.IRecipesGui").getMethod("show", Class.forName("mezz.jei.api.recipe.IFocus")).invoke(gui, focus);
            return true;
        } catch (ClassNotFoundException e) {
            log("SKIP jei not installed");
            return false;
        } catch (Throwable t) {
            log("FAIL jei show threw " + t);
            t.printStackTrace();
            return false;
        }
    }

    private static void buildSteps() {
        steps.add(new Step("build", () -> server(() -> {
            mc().getSingleplayerServer().getCommands().performPrefixedCommand(
                mc().getSingleplayerServer().createCommandSourceStack().withSuppressedOutput(), "time set noon");
            mc().getSingleplayerServer().getCommands().performPrefixedCommand(
                mc().getSingleplayerServer().createCommandSourceStack().withSuppressedOutput(), "weather clear 1000000");
            BlockPos p = sp().blockPosition();
            BlockPos o = new BlockPos(p.getX(), level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()), p.getZ());
            for (int x = -3; x <= 12; x++) {
                for (int z = -3; z <= 6; z++) {
                    level().setBlock(o.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                    for (int y = 1; y <= 5; y++) {
                        level().setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            Block mfsu = block("ic2r:mfsu");
            SolarPanelTier[] tiers = SolarPanelTier.values();
            for (int i = 0; i < 4; i++) {
                BlockPos s = o.offset(i * 2, 1, 0);
                level().setBlock(s, mfsu.defaultBlockState(), 3);
                if (mfsu instanceof IWrenchAble w) {
                    w.setFacing(level(), s, Direction.NORTH, sp());
                }
                panels[i] = s.above();
                level().setBlock(panels[i], SolarPanels.BLOCKS.get(tiers[i]).get().defaultBlockState(), 3);
            }
            origin = o;
            String biome = level().getBiome(o.above(2)).unwrapKey().map(k -> k.identifier().toString()).orElse("?");
            boolean wet = level().getBiome(o.above(2)).value().hasPrecipitation();
            log("platform biome=" + biome + " hasPrecipitation=" + wet);
            if (!wet) {
                // The test-world preset biome never rains; make the platform plains so the rain step can be seen.
                mc().getSingleplayerServer().getCommands().performPrefixedCommand(
                    mc().getSingleplayerServer().createCommandSourceStack().withSuppressedOutput(),
                    "fillbiome " + (o.getX() - 8) + " " + (o.getY() - 4) + " " + (o.getZ() - 8) + " "
                        + (o.getX() + 20) + " " + (o.getY() + 12) + " " + (o.getZ() + 14) + " minecraft:plains");
                log("after fillbiome hasPrecipitation=" + level().getBiome(o.above(2)).value().hasPrecipitation());
            }
            // Lone Ultimate panel with nothing attached, so its buffer fills up.
            lone = o.offset(11, 1, 3);
            level().setBlock(lone, SolarPanels.BLOCKS.get(SolarPanelTier.ULTIMATE).get().defaultBlockState(), 3);
            roofed = o.offset(9, 1, 0);
            level().setBlock(roofed, SolarPanels.BLOCKS.get(SolarPanelTier.HYBRID).get().defaultBlockState(), 3);
            level().setBlock(roofed.above(2), Blocks.STONE.defaultBlockState(), 3);
            if (level().getBlockEntity(panels[3]) instanceof SolarPanelBlockEntity be) {
                be.chargeSlot().setItem(0, new ItemStack(BuiltInRegistries.ITEM.get(Identifier.parse("ic2r:re_battery")).get().value()));
            }
            for (int i = 0; i < 4; i++) {
                sp().getInventory().setItem(i, new ItemStack(SolarPanels.ITEMS.get(tiers[i]).get(), 16));
            }
            sp().getAbilities().flying = true;
            sp().onUpdateAbilities();
            sp().teleportTo(level(), o.getX() + 4.5, o.getY() + 4.2, o.getZ() + 5.5, Set.of(), 180f, 30f, false);
        }), 100, "solar_1_panels_day.png", () -> "PASS build: 4 panels on MFSUs + roofed hybrid"));
        steps.add(new Step("gui_quantum_day", () -> open(panels[3]), 50, "solar_2_quantum_gui_day.png",
            guiCheck("gui_quantum_day", 2048, SolarPanelBlockEntity.STATUS_DAY)));
        steps.add(new Step("gui_advanced_day", () -> open(panels[0]), 50, "solar_3_advanced_gui_day.png",
            guiCheck("gui_advanced_day", 8, SolarPanelBlockEntity.STATUS_DAY)));
        steps.add(new Step("gui_lone_buffer", () -> open(lone), 50, "solar_3b_ultimate_gui_buffer_filling.png",
            () -> {
                if (!(mc().gui.screen() instanceof SolarPanelScreen screen)) {
                    return "FAIL gui_lone_buffer: screen=" + mc().gui.screen();
                }
                int stored = screen.getMenu().stored();
                return (stored > 0 ? "PASS " : "FAIL ") + "gui_lone_buffer: stored=" + stored + " of " + SolarPanelTier.ULTIMATE.capacity;
            }));
        steps.add(new Step("night", () -> {
            server(() -> sp().closeContainer());
            cmd("time set midnight");
        }, 60, "solar_4_panels_night.png", () -> "PASS night set"));
        steps.add(new Step("gui_ultimate_night", () -> open(panels[2]), 50, "solar_5_ultimate_gui_night.png",
            guiCheck("gui_ultimate_night", 64, SolarPanelBlockEntity.STATUS_NIGHT)));
        steps.add(new Step("gui_roofed", () -> open(roofed), 50, "solar_6_roofed_gui_no_sky.png",
            guiCheck("gui_roofed", 0, SolarPanelBlockEntity.STATUS_NO_SKY)));
        steps.add(new Step("rain", () -> {
            server(() -> sp().closeContainer());
            cmd("time set noon");
            cmd("weather rain 1000000");
        }, 100, null, () -> {
            boolean raining = mc().getSingleplayerServer().submit(() -> level().isRaining()).join();
            if (!raining) {
                // The command did not take in this world; set the weather directly like /weather does.
                server(() -> mc().getSingleplayerServer().setWeatherParameters(0, 1000000, true, false));
            }
            return "PASS rain set (command raining=" + raining + ")";
        }));
        steps.add(new Step("rain_wait", () -> {}, 80, "solar_7a_panels_rain.png",
            () -> "PASS rain now=" + mc().getSingleplayerServer().submit(() -> level().isRaining()).join()));
        steps.add(new Step("gui_hybrid_rain", () -> open(panels[1]), 50, "solar_7b_hybrid_gui_rain.png",
            guiCheck("gui_hybrid_rain", 8, SolarPanelBlockEntity.STATUS_RAIN)));
        steps.add(new Step("clear", () -> {
            server(() -> sp().closeContainer());
            cmd("weather clear 1000000");
        }, 60, null, null));
        SolarPanelTier[] tiers = SolarPanelTier.values();
        for (int i = 0; i < 4; i++) {
            SolarPanelTier tier = tiers[i];
            String name = "jei_" + tier.id;
            steps.add(new Step(name, () -> {
                mc().gui.setScreen(null);
                showJei(new ItemStack(SolarPanels.ITEMS.get(tier).get()));
            }, 40, "solar_" + (8 + i) + "_jei_" + tier.id + ".png",
                () -> {
                    Object screen = mc().gui.screen();
                    String cls = screen == null ? "null" : screen.getClass().getName();
                    return (cls.contains("jei") ? "PASS " : "FAIL ") + name + ": screen=" + cls;
                }));
        }
    }
}
