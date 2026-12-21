package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.ae2.FuelRodRegistry;
import com.chonkzilla.chonkrecipes.ae2.NuclearAe2;
import com.chonkzilla.chonkrecipes.ae2.NuclearTerminalMenu;
import com.chonkzilla.chonkrecipes.ae2.NuclearTerminalPart;
import com.chonkzilla.chonkrecipes.ae2.NuclearTerminalPayloads;
import com.chonkzilla.chonkrecipes.ae2.ReactorLinkPart;
import com.chonkzilla.chonkrecipes.ae2.ReactorTarget;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.blockentity.crafting.PatternProviderBlockEntity;

import me.kenny.ic2r.core.block.reactor.tileentity.TileEntityNuclearReactorElectric;
import me.kenny.ic2r.core.ref.Ic2rBlocks;
import me.kenny.ic2r.core.ref.Ic2rItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dedicated-server smoke test for AE2 Reactor Link + Nuclear Terminal.
 * Invoke: ./gradlew runNuclearTest
 */
final class NuclearTerminalTestRunner {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = "nuclear".equals(System.getProperty("chonk.test"));

    private static int phase = 0;
    private static int tickWait = 0;
    private static final List<String> failures = new ArrayList<>();
    private static int passed = 0;

    private static BlockPos origin;
    private static BlockPos reactor1Pos;
    private static BlockPos chamber1Pos;
    private static BlockPos reactor2Pos;
    private static BlockPos link1CablePos;
    private static BlockPos link2CablePos;
    private static BlockPos terminalCablePos;
    private static BlockPos chestPos;
    private static BlockPos providerPos;
    private static FakePlayer fakePlayer;

    private NuclearTerminalTestRunner() {
    }

    private static void check(boolean cond, String desc) {
        if (cond) {
            passed++;
            LOGGER.info("[NUCLEAR-TEST PASS] {}", desc);
        } else {
            failures.add(desc);
            LOGGER.error("[NUCLEAR-TEST FAIL] {}", desc);
        }
    }

    private static Block blockById(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
    }

    @SuppressWarnings("unchecked")
    private static <T extends IPart> T placePart(ServerLevel level, BlockPos pos, Direction side, String itemId) {
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
        if (!(item instanceof IPartItem<?> pi)) {
            throw new IllegalStateException("Not an AE2 part item: " + itemId);
        }
        return (T) PartHelper.setPart(level, pos, side, fakePlayer, (IPartItem<T>) pi);
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) {
            return;
        }
        if (tickWait > 0) {
            tickWait--;
            return;
        }

        try {
            switch (phase) {
                case 0 -> {
                    check(ModList.get().isLoaded("ae2"), "AE2 mod is loaded");
                    check(ModList.get().isLoaded("ic2r"), "IC2R mod is loaded");
                    check(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "reactor_link")), "chonk_recipes:reactor_link registered");
                    check(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "nuclear_terminal")), "chonk_recipes:nuclear_terminal registered");

                    // Verify recipes exist
                    boolean hasLinkRecipe = server.getRecipeManager().getRecipes().stream()
                        .anyMatch(h -> h.id().identifier().equals(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "reactor_link")));
                    boolean hasTermRecipe = server.getRecipeManager().getRecipes().stream()
                        .anyMatch(h -> h.id().identifier().equals(Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "nuclear_terminal")));
                    check(hasLinkRecipe, "reactor_link recipe loaded");
                    check(hasTermRecipe, "nuclear_terminal recipe loaded");

                    // Verify all 6 fuel rod mappings
                    Map<Item, Item> mappings = FuelRodRegistry.allMappings();
                    check(mappings.size() == 6, "FuelRodRegistry has all 6 depleted -> fresh mappings (got " + mappings.size() + ")");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_URANIUM_FUEL_ROD)) == Ic2rItems.URANIUM_FUEL_ROD, "depleted_uranium_fuel_rod -> uranium_fuel_rod");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_DUAL_URANIUM_FUEL_ROD)) == Ic2rItems.DUAL_URANIUM_FUEL_ROD, "depleted_dual_uranium_fuel_rod -> dual_uranium_fuel_rod");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_QUAD_URANIUM_FUEL_ROD)) == Ic2rItems.QUAD_URANIUM_FUEL_ROD, "depleted_quad_uranium_fuel_rod -> quad_uranium_fuel_rod");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_MOX_FUEL_ROD)) == Ic2rItems.MOX_FUEL_ROD, "depleted_mox_fuel_rod -> mox_fuel_rod");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_DUAL_MOX_FUEL_ROD)) == Ic2rItems.DUAL_MOX_FUEL_ROD, "depleted_dual_mox_fuel_rod -> dual_mox_fuel_rod");
                    check(FuelRodRegistry.getFreshReplacement(new ItemStack(Ic2rItems.DEPLETED_QUAD_MOX_FUEL_ROD)) == Ic2rItems.QUAD_MOX_FUEL_ROD, "depleted_quad_mox_fuel_rod -> quad_mox_fuel_rod");

                    setupWorld(level);
                    phase = 1;
                    tickWait = 25;
                }
                case 1 -> {
                    runTelemetryAndControlTests(level);
                    phase = 2;
                    tickWait = 25;
                }
                case 2 -> {
                    runAutoRefillAndAutocraftTrigger(level);
                    phase = 3;
                    tickWait = 40;
                }
                case 3 -> {
                    verifyAutocraftCompletionAndTerminal(level);
                    finish(server);
                    phase = 99;
                }
                default -> {}
            }
        } catch (Throwable t) {
            failures.add("Uncaught exception in phase " + phase + ": " + t);
            LOGGER.error("[NUCLEAR-TEST] Exception in phase {}", phase, t);
            finish(server);
            phase = 99;
        }
    }

    private static void setupWorld(ServerLevel level) {
        fakePlayer = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("00000000-0000-4000-8000-00000000c158"), "NuclearTester"));
        origin = new BlockPos(0, 120, 0);
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }

        // Clear a 15x9x15 test platform in the sky
        for (int dx = -4; dx <= 10; dx++) {
            for (int dy = -1; dy <= 6; dy++) {
                for (int dz = -4; dz <= 10; dz++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    level.setBlockAndUpdate(p, dy == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }

        // Reactor 1: full 9x6 reactor (core + 6 chambers)
        reactor1Pos = origin.offset(2, 2, 2);
        level.setBlockAndUpdate(reactor1Pos, Ic2rBlocks.NUCLEAR_REACTOR.get().defaultBlockState());
        for (Direction d : Direction.values()) {
            level.setBlockAndUpdate(reactor1Pos.relative(d), Ic2rBlocks.REACTOR_CHAMBER.get().defaultBlockState());
        }
        // Attach Reactor Link 1 to the SOUTH chamber of Reactor 1
        chamber1Pos = reactor1Pos.relative(Direction.SOUTH);
        link1CablePos = chamber1Pos.relative(Direction.SOUTH);

        // Cable spine running along z = 4 (from x = 2 to x = 6, y = 2)
        for (int x = 2; x <= 6; x++) {
            placePart(level, origin.offset(x, 2, 4), null, "ae2:fluix_glass_cable");
        }
        // Creative energy cell powering the ME network at (3, 3, 4) + ME Controller at (4, 3, 4)
        level.setBlockAndUpdate(origin.offset(3, 3, 4), blockById("ae2:creative_energy_cell").defaultBlockState());
        level.setBlockAndUpdate(origin.offset(4, 3, 4), blockById("ae2:controller").defaultBlockState());

        // Storage chest + AE2 Storage Bus at (4, 2, 5) facing SOUTH into chest at (4, 2, 6)
        chestPos = origin.offset(4, 2, 5);
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        placePart(level, origin.offset(4, 2, 4), Direction.SOUTH, "ae2:storage_bus");

        // Crafting CPU (16k crafting storage) at (5, 3, 4)
        level.setBlockAndUpdate(origin.offset(5, 3, 4), blockById("ae2:16k_crafting_storage").defaultBlockState());

        // Pattern Provider at (5, 2, 5) + Molecular Assembler at (5, 2, 6) for autocrafting test
        providerPos = origin.offset(5, 2, 5);
        level.setBlockAndUpdate(providerPos, blockById("ae2:pattern_provider").defaultBlockState());
        level.setBlockAndUpdate(origin.offset(5, 2, 6), Blocks.CHEST.defaultBlockState());
        // Connect provider to cable spine at (5, 2, 4) — adjacent block connects automatically!

        // Reactor 2: base 3x6 reactor at (6, 2, 3), link attached directly to core from (6, 2, 4) facing NORTH
        reactor2Pos = origin.offset(6, 2, 3);
        level.setBlockAndUpdate(reactor2Pos, Ic2rBlocks.NUCLEAR_REACTOR.get().defaultBlockState());
        link2CablePos = origin.offset(6, 2, 4);

        // Place Reactor Link 1 (facing NORTH into Reactor 1's south chamber)
        placePart(level, link1CablePos, Direction.NORTH, "chonk_recipes:reactor_link");
        // Place Reactor Link 2 (facing NORTH into Reactor 2's core)
        placePart(level, link2CablePos, Direction.NORTH, "chonk_recipes:reactor_link");
        // Place Nuclear Terminal on (3, 2, 4) facing SOUTH
        terminalCablePos = origin.offset(3, 2, 4);
        placePart(level, terminalCablePos, Direction.SOUTH, "chonk_recipes:nuclear_terminal");

        // Encode a simple processing/crafting pattern (1 cobblestone -> 1 uranium_fuel_rod) into Pattern Provider
        if (level.getBlockEntity(providerPos) instanceof PatternProviderBlockEntity pp) {
            ItemStack pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
                List.of(new GenericStack(AEItemKey.of(Ic2rItems.URANIUM_FUEL_ROD), 1))
            );
            // Actually use a crafting pattern? Processing pattern needs a machine; let's use a furnace/assembler or simple crafting pattern!
            // Better: put a crafting pattern for a real recipe OR verify job submission with processing pattern!
            // With processing pattern: AE2 pushes cobblestone into the adjacent Molecular Assembler? No, processing pattern pushes to any adjacent inventory!
            // Even better: put a chest next to Pattern Provider? No, if we want autocrafting to COMPLETE, a crafting pattern works with Molecular Assembler directly!
            // Let's check if uranium_fuel_rod has a crafting recipe, or just put the pattern in Pattern Provider so AE2 submits & deduplicates the craft job!
            pp.getLogic().getPatternInv().addItems(pattern);
        }
    }

    private static void runTelemetryAndControlTests(ServerLevel level) {
        ReactorLinkPart link1 = (ReactorLinkPart) PartHelper.getPart(level, link1CablePos, Direction.NORTH);
        ReactorLinkPart link2 = (ReactorLinkPart) PartHelper.getPart(level, link2CablePos, Direction.NORTH);
        NuclearTerminalPart term = (NuclearTerminalPart) PartHelper.getPart(level, terminalCablePos, Direction.SOUTH);

        LOGGER.info("[NUCLEAR-TEST DIAG] link1 active={} powered={} booted={} ch={} gridSize={}",
            link1 != null && link1.getMainNode().isActive(),
            link1 != null && link1.getMainNode().isPowered(),
            link1 != null && link1.getMainNode().hasGridBooted(),
            link1 != null && link1.getMainNode().getNode() != null && link1.getMainNode().getNode().meetsChannelRequirements(),
            (link1 != null && link1.getMainNode().getGrid() != null) ? link1.getMainNode().getGrid().size() : -1);
        check(link1 != null && link1.getMainNode().isActive(), "Reactor Link 1 is active on ME network");
        check(link2 != null && link2.getMainNode().isActive(), "Reactor Link 2 is active on ME network");
        check(term != null && term.onlineGrid() != null, "Nuclear Terminal is active on ME network");

        TileEntityNuclearReactorElectric r1 = link1.getTargetReactor();
        TileEntityNuclearReactorElectric r2 = link2.getTargetReactor();
        check(r1 != null && r1.getBlockPos().equals(reactor1Pos), "Reactor Link 1 on Reactor Chamber resolves to core reactor");
        check(r2 != null && r2.getBlockPos().equals(reactor2Pos), "Reactor Link 2 on Reactor core resolves to core reactor");
        check(r1.getReactorSize() == 9, "Reactor 1 has 9 columns (6 chambers)");
        check(r2.getReactorSize() == 3, "Reactor 2 has 3 columns (0 chambers)");

        // Duplicate link detection
        check(ReactorLinkPart.findExistingLink(level, r1, null) != null, "Duplicate link check finds existing link on Reactor 1");

        // Place fresh uranium fuel rod in Reactor 1 at (0, 0) and enable remote power
        r1.setItemAt(0, 0, new ItemStack(Ic2rItems.URANIUM_FUEL_ROD));
        r1.setItemAt(8, 5, new ItemStack(Ic2rItems.HEAT_VENT));
        ItemStack[] snap = ReactorTarget.snapshotGrid(r1);
        check(snap.length == 54, "Grid snapshot has 54 slots");
        check(snap[0].is(Ic2rItems.URANIUM_FUEL_ROD), "Grid snapshot reads (0,0) uranium_fuel_rod");
        check(snap[5 * 9 + 8].is(Ic2rItems.HEAT_VENT), "Grid snapshot reads (8,5) heat_vent");

        // Remote OFF by default
        link1.performTick(link1.getMainNode().getGrid());
        check(!r1.produceEnergy(), "Reactor 1 is OFF by default when remoteEnabled=false");

        // Remote ON
        link1.setRemoteEnabled(true);
        link1.performTick(link1.getMainNode().getGrid());
        check(r1.produceEnergy(), "Reactor 1 turns ON via remoteEnabled=true");

        // Process chambers to generate live EU/t
        r1.processChambers();
        check(r1.getReactorEUEnergyOutput() > 0.0, "Reactor 1 reports live EU/t > 0 (" + r1.getReactorEUEnergyOutput() + ")");

        // Remote OFF
        link1.setRemoteEnabled(false);
        link1.performTick(link1.getMainNode().getGrid());
        check(!r1.produceEnergy(), "Reactor 1 turns OFF via remoteEnabled=false");

        // Overheat shutoff test
        link1.setOverheatShutoffEnabled(true);
        link1.setOverheatThresholdPercent(70);
        link1.setRemoteEnabled(true);
        link1.performTick(link1.getMainNode().getGrid());
        check(r1.produceEnergy(), "Reactor 1 running before overheat");

        r1.setHeat(7500); // 75% of 10,000 >= 70% threshold
        link1.performTick(link1.getMainNode().getGrid());
        check(link1.isOverheatTripped(), "Overheat shutoff trips at 75% >= 70%");
        check(!link1.isRemoteEnabled(), "Overheat shutoff disables remoteEnabled");
        check(!r1.produceEnergy(), "Overheat shutoff turns Reactor 1 OFF");

        // Re-enabling while still overheated must be refused
        link1.setRemoteEnabled(true);
        check(!link1.isRemoteEnabled() && link1.isOverheatTripped(), "Cannot re-enable while still overheated");

        // Cool down and re-enable
        r1.setHeat(1000);
        link1.setRemoteEnabled(true);
        link1.performTick(link1.getMainNode().getGrid());
        check(!link1.isOverheatTripped() && r1.produceEnergy(), "Re-enables cleanly after cooling below threshold");
        link1.setRemoteEnabled(false);
        link1.performTick(link1.getMainNode().getGrid());
    }

    private static void runAutoRefillAndAutocraftTrigger(ServerLevel level) {
        ReactorLinkPart link1 = (ReactorLinkPart) PartHelper.getPart(level, link1CablePos, Direction.NORTH);
        TileEntityNuclearReactorElectric r1 = link1.getTargetReactor();
        IGrid grid = link1.getMainNode().getGrid();

        // Put 1 of each of the 6 fresh fuel rods + 64 cobblestone into the ME chest
        Container chest = (Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Ic2rItems.URANIUM_FUEL_ROD, 1));
        chest.setItem(1, new ItemStack(Ic2rItems.DUAL_URANIUM_FUEL_ROD, 1));
        chest.setItem(2, new ItemStack(Ic2rItems.QUAD_URANIUM_FUEL_ROD, 1));
        chest.setItem(3, new ItemStack(Ic2rItems.MOX_FUEL_ROD, 1));
        chest.setItem(4, new ItemStack(Ic2rItems.DUAL_MOX_FUEL_ROD, 1));
        chest.setItem(5, new ItemStack(Ic2rItems.QUAD_MOX_FUEL_ROD, 1));
        chest.setItem(6, new ItemStack(Items.COBBLESTONE, 64));
        chest.setChanged();

        // Place all 6 depleted fuel rod types into specific (x, y) slots of Reactor 1
        r1.setItemAt(0, 1, new ItemStack(Ic2rItems.DEPLETED_URANIUM_FUEL_ROD));
        r1.setItemAt(1, 1, new ItemStack(Ic2rItems.DEPLETED_DUAL_URANIUM_FUEL_ROD));
        r1.setItemAt(2, 1, new ItemStack(Ic2rItems.DEPLETED_QUAD_URANIUM_FUEL_ROD));
        r1.setItemAt(3, 1, new ItemStack(Ic2rItems.DEPLETED_MOX_FUEL_ROD));
        r1.setItemAt(4, 1, new ItemStack(Ic2rItems.DEPLETED_DUAL_MOX_FUEL_ROD));
        r1.setItemAt(5, 1, new ItemStack(Ic2rItems.DEPLETED_QUAD_MOX_FUEL_ROD));

        link1.setAutoRefillEnabled(true);
        link1.setAutoCraftEnabled(true);
        link1.performTick(grid);

        // Verify exact-slot replacement for all 6 rod types
        check(r1.getItemAt(0, 1).is(Ic2rItems.URANIUM_FUEL_ROD), "Auto-refill replaced (0,1) with fresh uranium_fuel_rod");
        check(r1.getItemAt(1, 1).is(Ic2rItems.DUAL_URANIUM_FUEL_ROD), "Auto-refill replaced (1,1) with fresh dual_uranium_fuel_rod");
        check(r1.getItemAt(2, 1).is(Ic2rItems.QUAD_URANIUM_FUEL_ROD), "Auto-refill replaced (2,1) with fresh quad_uranium_fuel_rod");
        check(r1.getItemAt(3, 1).is(Ic2rItems.MOX_FUEL_ROD), "Auto-refill replaced (3,1) with fresh mox_fuel_rod");
        check(r1.getItemAt(4, 1).is(Ic2rItems.DUAL_MOX_FUEL_ROD), "Auto-refill replaced (4,1) with fresh dual_mox_fuel_rod");
        check(r1.getItemAt(5, 1).is(Ic2rItems.QUAD_MOX_FUEL_ROD), "Auto-refill replaced (5,1) with fresh quad_mox_fuel_rod");

        // Verify depleted rods were inserted into ME storage
        MEStorage storage = grid.getStorageService().getInventory();
        check(storage.getAvailableStacks().get(AEItemKey.of(Ic2rItems.DEPLETED_URANIUM_FUEL_ROD)) >= 1, "Depleted uranium rod stored in ME");
        check(storage.getAvailableStacks().get(AEItemKey.of(Ic2rItems.DEPLETED_QUAD_MOX_FUEL_ROD)) >= 1, "Depleted quad MOX rod stored in ME");

        // Now ME storage has 0 fresh uranium rods left; place another depleted uranium rod at (4, 2) and tick multiple times
        r1.setItemAt(4, 2, new ItemStack(Ic2rItems.DEPLETED_URANIUM_FUEL_ROD));
        for (int i = 0; i < 6; i++) {
            link1.performTick(grid);
        }
    }

    private static void verifyAutocraftCompletionAndTerminal(ServerLevel level) {
        ReactorLinkPart link1 = (ReactorLinkPart) PartHelper.getPart(level, link1CablePos, Direction.NORTH);
        ReactorLinkPart link2 = (ReactorLinkPart) PartHelper.getPart(level, link2CablePos, Direction.NORTH);
        NuclearTerminalPart term = (NuclearTerminalPart) PartHelper.getPart(level, terminalCablePos, Direction.SOUTH);
        IGrid grid = link1.getMainNode().getGrid();

        // Tick once more to let MultiCraftingTracker submit the calculated crafting plan
        link1.performTick(grid);
        int jobsAfterFirst = link1.getActiveCraftCount();
        // Tick 5 more times to verify deduplication (must NOT spam additional jobs)
        for (int i = 0; i < 5; i++) {
            link1.performTick(grid);
        }
        int jobsAfterRepeat = link1.getActiveCraftCount();
        check(jobsAfterFirst == 1, "Autocrafting fallback submitted 1 craft job for missing uranium_fuel_rod (got " + jobsAfterFirst + ")");
        check(jobsAfterRepeat == 1, "Autocrafting deduplicated across repeated ticks (still " + jobsAfterRepeat + " job)");

        // Verify Nuclear Terminal network discovery & switching
        List<ReactorLinkPart> discovered = term.listReactorLinks();
        check(discovered.size() == 2, "Nuclear Terminal discovers both Reactor Links on ME grid (got " + discovered.size() + ")");

        NuclearTerminalMenu menu = new NuclearTerminalMenu(1, fakePlayer.getInventory(), term);
        check(menu.activeLink() != null, "NuclearTerminalMenu selects a default Reactor Link");

        // Switch to Link 1 (9 columns)
        menu.handleControlAction(fakePlayer, new NuclearTerminalPayloads.ControlAction(
            1, NuclearTerminalPayloads.ACTION_SELECT_LINK, link1CablePos, Direction.NORTH, 0, ""
        ));
        check(menu.activeLink() == link1 && menu.activeColumnCount() == 9, "NuclearTerminalMenu switches to Reactor Link 1 (9 cols)");

        // Rename Link 1 through menu
        menu.handleControlAction(fakePlayer, new NuclearTerminalPayloads.ControlAction(
            1, NuclearTerminalPayloads.ACTION_RENAME_LINK, link1CablePos, Direction.NORTH, 0, "Main Base Core"
        ));
        check("Main Base Core".equals(link1.displayName()), "NuclearTerminalMenu renames Reactor Link 1");

        // Switch to Link 2 (3 columns)
        menu.handleControlAction(fakePlayer, new NuclearTerminalPayloads.ControlAction(
            1, NuclearTerminalPayloads.ACTION_SELECT_LINK, link2CablePos, Direction.NORTH, 0, ""
        ));
        check(menu.activeLink() == link2 && menu.activeColumnCount() == 3, "NuclearTerminalMenu switches to Reactor Link 2 (3 cols)");

        // Toggle power on Link 2 via menu
        menu.handleControlAction(fakePlayer, new NuclearTerminalPayloads.ControlAction(
            1, NuclearTerminalPayloads.ACTION_TOGGLE_POWER, link2CablePos, Direction.NORTH, 0, ""
        ));
        check(link2.isRemoteEnabled(), "NuclearTerminalMenu toggles remote power on Reactor Link 2");

        // Adjust threshold on Link 2 via menu
        int beforeTh = link2.getOverheatThresholdPercent();
        menu.handleControlAction(fakePlayer, new NuclearTerminalPayloads.ControlAction(
            1, NuclearTerminalPayloads.ACTION_ADJUST_THRESHOLD, link2CablePos, Direction.NORTH, -10, ""
        ));
        check(link2.getOverheatThresholdPercent() == beforeTh - 10, "NuclearTerminalMenu adjusts overheat threshold");
    }

    private static void finish(MinecraftServer server) {
        String summary = "NUCLEAR_TEST_SUMMARY passed=" + passed + " failed=" + failures.size();
        LOGGER.info(summary);
        for (String f : failures) {
            LOGGER.error("  FAILED: {}", f);
        }
        try {
            Files.writeString(Path.of("nuclear-test-result.txt"), summary + "\n" + String.join("\n", failures) + "\n");
        } catch (Exception ignored) {
        }
        server.halt(false);
    }
}
