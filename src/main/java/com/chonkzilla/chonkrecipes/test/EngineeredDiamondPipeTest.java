package com.chonkzilla.chonkrecipes.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chonkzilla.chonkrecipes.bc.EngineeredDiamondPipeMenu;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredDiamondWood;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredDiamondWood.FilterMode;
import com.mojang.authlib.GameProfile;

import buildcraft.core.BCCoreBlocks;
import buildcraft.core.block.BlockEngine_BC8;
import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileTank;
import buildcraft.lib.engine.TileEngineBase_BC8;
import buildcraft.lib.internal.enums.EnumEngineType;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.BCTransportPipes;
import buildcraft.transport.internal.pipe.PipeApi;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWood;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Server checks for the Engineered Diamond Wooden Pipe (item and fluid): registration, recipe,
 * menu (18 filter slots, mode buttons, Extraction toggle), NBT, housing/ring, and the four filter
 * modes compared side by side with BuildCraft's own diamond wooden pipe + 4 redstone engines on
 * identical sources. Enabled with {@code -Dchonk.test=engdiamond}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class EngineeredDiamondPipeTest {
    static final BlockPos ORIGIN = new BlockPos(64, 90, 64);
    static final int PHASE_TICKS = Integer.getInteger("chonk.engdiamond.ticks", 2400);
    static int failures = 0;
    static int passes = 0;
    static int tick = 0;
    static int phase = 0;
    static boolean running = false;
    static ServerLevel level;
    static FakePlayer placer;
    static final List<Rig> rigs = new ArrayList<>();
    static final Map<String, String> phaseA = new LinkedHashMap<>();

    static void log(String s) {
        System.out.println("CHONKTEST ENGDIAMOND " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            passes++;
            log("PASS " + label + " " + detail);
        } else {
            failures++;
            log("FAIL " + label + " " + detail);
        }
    }

    static final class Rig {
        final String name;
        final boolean fluid;
        final boolean bc;
        final BlockPos source;
        final BlockPos pipePos;
        TilePipeHolder pipe;

        Rig(String name, boolean fluid, boolean bc, BlockPos source, BlockPos pipePos) {
            this.name = name;
            this.fluid = fluid;
            this.bc = bc;
            this.source = source;
            this.pipePos = pipePos;
        }

        PipeBehaviourEngineeredDiamondWood ours() {
            return (PipeBehaviourEngineeredDiamondWood) pipe.getPipe().getBehaviour();
        }

        PipeBehaviourWoodDiamond bcDiamond() {
            return (PipeBehaviourWoodDiamond) pipe.getPipe().getBehaviour();
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"engdiamond".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        try {
            setup(srv);
            running = true;
            log("INFO setup done");
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL setup exception " + t);
            finish(srv);
        }
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    static void setup(MinecraftServer srv) throws Exception {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        level = w;
        for (int cx = (ORIGIN.getX() - 8) >> 4; cx <= (ORIGIN.getX() + 200) >> 4; cx++) {
            for (int cz = (ORIGIN.getZ() - 16) >> 4; cz <= (ORIGIN.getZ() + 16) >> 4; cz++) {
                w.setChunkForced(cx, cz, true);
            }
        }
        w.getChunkAt(ORIGIN);
        placer = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000098"), "chonk_engdiamond_test"));
        placer.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);

        // --- registry / recipe ---
        Item diaItem = item("chonk_recipes:engineered_diamond_wood_item");
        Item diaFluid = item("chonk_recipes:engineered_diamond_wood_fluid");
        check(diaItem == EngineeredPipes.DIAMOND_ITEM.get(), "item_registered", String.valueOf(diaItem));
        check(diaFluid == EngineeredPipes.DIAMOND_FLUID.get(), "fluid_registered", String.valueOf(diaFluid));
        check(EngineeredPipes.isEngineered(EngineeredPipes.DEFINITION_DIAMOND_ITEM)
            && EngineeredPipes.isEngineered(EngineeredPipes.DEFINITION_DIAMOND_FLUID), "counts_as_engineered_pipe", "housing/ring geometry applies");
        {
            // Item: glass corners, diamond gear top, iron ingots beside the Engineered Wooden Extraction Pipe,
            // BuildCraft iron chipset or IC2 electronic circuit at the bottom.
            var rec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:engineered_diamond_wood_item")));
            check(rec.isPresent(), "recipe_item_present", String.valueOf(rec.map(r -> r.id()).orElse(null)));
            Item glass = Items.GLASS, stained = item("minecraft:orange_stained_glass");
            Item gear = item("buildcraftcore:gears/gear_diamond");
            Item iron = Items.IRON_INGOT;
            Item eng = item("chonk_recipes:engineered_wood_item");
            for (String circuitId : new String[] {"buildcraftsilicon:redstone_chipset/iron", "ic2r:circuit"}) {
                Item circuit = item(circuitId);
                CraftingInput input = CraftingInput.of(3, 3, List.of(
                    new ItemStack(glass), new ItemStack(gear), new ItemStack(stained),
                    new ItemStack(iron), new ItemStack(eng), new ItemStack(iron),
                    new ItemStack(stained), new ItemStack(circuit), new ItemStack(glass)));
                var match = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w);
                ItemStack out = match.map(h -> h.value().assemble(input)).orElse(ItemStack.EMPTY);
                check(circuit != Items.AIR && out.getItem() == diaItem, "recipe_item_crafts_with_" + circuitId.replace('/', '_').replace(':', '_'),
                    "matched=" + match.map(h -> h.id().identifier().toString()).orElse("none") + " out=" + out);
            }
            CraftingInput old = CraftingInput.of(2, 1, List.of(new ItemStack(eng), new ItemStack(Items.DIAMOND)));
            var oldMatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, old, w);
            check(oldMatch.isEmpty() || oldMatch.get().value().assemble(old).getItem() != diaItem, "recipe_item_old_diamond_recipe_gone",
                "matched=" + oldMatch.map(h -> h.id().identifier().toString()).orElse("none"));
            CraftingInput noCircuit = CraftingInput.of(3, 3, List.of(
                new ItemStack(glass), new ItemStack(gear), new ItemStack(glass),
                new ItemStack(iron), new ItemStack(eng), new ItemStack(iron),
                new ItemStack(glass), ItemStack.EMPTY, new ItemStack(glass)));
            var noMatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, noCircuit, w);
            check(noMatch.isEmpty() || noMatch.get().value().assemble(noCircuit).getItem() != diaItem, "recipe_item_needs_circuit",
                "matched=" + noMatch.map(h -> h.id().identifier().toString()).orElse("none"));
            // Fluid: Engineered Diamond Wooden Pipe + 1 Pipe Sealant.
            var frec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:engineered_diamond_wood_fluid")));
            check(frec.isPresent(), "recipe_fluid_present", String.valueOf(frec.map(r -> r.id()).orElse(null)));
            Item sealant = item("buildcrafttransport:waterproof");
            CraftingInput fin = CraftingInput.of(2, 1, List.of(new ItemStack(diaItem), new ItemStack(sealant)));
            var fmatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, fin, w);
            ItemStack fout = fmatch.map(h -> h.value().assemble(fin)).orElse(ItemStack.EMPTY);
            check(sealant != Items.AIR && fout.getItem() == diaFluid, "recipe_fluid_crafts_from_diamond_item_and_sealant",
                "matched=" + fmatch.map(h -> h.id().identifier().toString()).orElse("none") + " out=" + fout);
            CraftingInput fwrong = CraftingInput.of(2, 1, List.of(new ItemStack(item("chonk_recipes:engineered_wood_fluid")), new ItemStack(Items.DIAMOND)));
            var fw = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, fwrong, w);
            check(fw.isEmpty() || fw.get().value().assemble(fwrong).getItem() != diaFluid, "recipe_fluid_old_diamond_recipe_gone",
                "matched=" + fw.map(h -> h.id().identifier().toString()).orElse("none"));
        }
        if (BCTransportPipes.woodFluid != null) {
            PipeApi.FluidTransferInfo wood = PipeApi.getFluidTransferInfo(BCTransportPipes.woodFluid);
            PipeApi.FluidTransferInfo ours = PipeApi.getFluidTransferInfo(EngineeredPipes.DEFINITION_DIAMOND_FLUID);
            PipeApi.FluidTransferInfo bcDia = BCTransportPipes.diaWoodFluid != null ? PipeApi.getFluidTransferInfo(BCTransportPipes.diaWoodFluid) : null;
            PipeApi.FluidTransferInfo base = PipeApi.getFluidTransferInfo(EngineeredPipes.DEFINITION_FLUID);
            check(ours != null && ours.transferPerTick == 40 && base != null && base.transferPerTick == 40
                    && wood != null && ours.transferDelayMultiplier == wood.transferDelayMultiplier,
                "fluid_rate_is_40mb_per_tick", "diamond=" + info(ours) + " engineeredWood=" + info(base) + " wood=" + info(wood) + " bcDiamondWood=" + info(bcDia));
        }

        // --- rigs. Phase A: source holds cobblestone + dirt (water for fluids). Phase B: only dirt (lava).
        // Whitelist/blacklist filter cobblestone (water bucket) in slot 0; round robin filters cobblestone (water)
        // in slot 0 and dirt (lava bucket) in slot 12, the second row (BC's pipe: slot 8). ---
        rigs.clear();
        int i = 0;
        for (boolean fluid : new boolean[] {false, true}) {
            String k = fluid ? "fluid" : "item";
            rigs.add(buildRig(w, k + "_ours_whitelist", fluid, false, i++));
            rigs.add(buildRig(w, k + "_bc_whitelist", fluid, true, i++));
            rigs.add(buildRig(w, k + "_ours_blacklist", fluid, false, i++));
            rigs.add(buildRig(w, k + "_bc_blacklist", fluid, true, i++));
            rigs.add(buildRig(w, k + "_ours_rr_skip", fluid, false, i++));
            rigs.add(buildRig(w, k + "_bc_rr_skip", fluid, true, i++));
            rigs.add(buildRig(w, k + "_ours_rr_block", fluid, false, i++));
            rigs.add(buildRig(w, k + "_bc_rr_block", fluid, true, i++));
            rigs.add(buildRig(w, k + "_ours_off", fluid, false, i++));
        }

        for (Rig r : rigs) {
            int mode = r.name.contains("whitelist") ? 0 : r.name.contains("blacklist") ? 1 : r.name.contains("rr_skip") ? 2 : 3;
            // Filters: cobblestone / water bucket in slot 0 and dirt / lava bucket in slot 12 (second row; BC's pipe has
            // only 9 slots, so its second filter goes in slot 8).
            boolean rr = r.name.contains("rr_");
            setFilters(r, 0, filterStack(r, 0), rr ? (r.bc ? 8 : 12) : -1, filterStack(r, 1));
            if (r.bc) {
                setMode(r, 0, mode);
                continue;
            }
            PipeBehaviourEngineeredDiamondWood b = r.ours();
            check(b.filters.getSlots() == 18, r.name + "_18_filter_slots", "slots=" + b.filters.getSlots());
            check(!b.isEnabled(), r.name + "_default_off", "enabled=" + b.isEnabled());
            EngineeredDiamondPipeMenu menu = new EngineeredDiamondPipeMenu(1, placer.getInventory(), b);
            int filterSlots = 0;
            for (var slot : menu.slots) {
                if (slot instanceof buildcraft.lib.gui.slot.SlotPhantom) {
                    filterSlots++;
                }
            }
            check(filterSlots == 18, r.name + "_menu_has_18_phantom_slots", "phantom=" + filterSlots + " total=" + menu.slots.size());
            boolean handled = menu.clickMenuButton(placer, EngineeredDiamondPipeMenu.BUTTON_TOGGLE);
            check(handled && b.isEnabled() && menu.isOn(), r.name + "_menu_toggle_on", "enabled=" + b.isEnabled());
            check(b.getTextureData(null).getTexture(0) == EngineeredPipeGeometry.TEX_INDEX_ON, r.name + "_tex_on", "tex=" + b.getTextureData(null).getTexture(0));
            for (int m = 0; m < 4; m++) {
                menu.clickMenuButton(placer, EngineeredDiamondPipeMenu.BUTTON_MODE_BASE + m);
                check(b.filterMode.ordinal() == m && menu.getMode().ordinal() == m, r.name + "_menu_mode_" + m, "mode=" + b.filterMode);
            }
            menu.clickMenuButton(placer, EngineeredDiamondPipeMenu.BUTTON_MODE_BASE + mode);
            check(b.filterMode.ordinal() == mode, r.name + "_mode_set", "mode=" + b.filterMode);
            if (r.name.endsWith("_off")) {
                menu.clickMenuButton(placer, EngineeredDiamondPipeMenu.BUTTON_TOGGLE);
                check(!b.isEnabled(), r.name + "_menu_toggle_off", "enabled=" + b.isEnabled());
            }
            menu.removed(placer);
            CompoundTag nbt = b.writeToNbt();
            PipeBehaviourEngineeredDiamondWood copy = new PipeBehaviourEngineeredDiamondWood(r.pipe.getPipe(), nbt);
            check(copy.isEnabled() == b.isEnabled() && copy.filterMode == b.filterMode
                    && !b.filters.getStackInSlot(0).isEmpty()
                    && b.filters.getStackInSlot(12).isEmpty() == copy.filters.getStackInSlot(12).isEmpty()
                    && ItemStack.isSameItem(copy.filters.getStackInSlot(0), b.filters.getStackInSlot(0))
                    && ItemStack.isSameItem(copy.filters.getStackInSlot(12), b.filters.getStackInSlot(12)),
                r.name + "_nbt_round_trip", "on=" + copy.isEnabled() + " mode=" + copy.filterMode
                    + " f0=" + copy.filters.getStackInSlot(0) + " f12=" + copy.filters.getStackInSlot(12));
            String bad = EngineeredPipeTexCheck.verify(b, b.isEnabled());
            check(bad == null, r.name + "_ring_on_extraction_side", bad == null ? EngineeredPipeTexCheck.describe(b) : bad);
            VoxelShape shape = w.getBlockState(r.pipePos).getCollisionShape(w, r.pipePos);
            AABB box = shape.bounds();
            check(box.minY <= 0.188 && box.maxY >= 0.812 && box.minY >= 0.18 && box.maxY <= 0.82,
                r.name + "_bulky_collision", box.toString());
        }
        srv.tickRateManager().requestGameToSprint(PHASE_TICKS * 2 + 400);
    }

    static String info(PipeApi.FluidTransferInfo i) {
        return i == null ? "null" : i.transferPerTick + "mB/t delay x" + i.transferDelayMultiplier;
    }

    /** Filter entries: items cobblestone/dirt; fluids water bucket/lava bucket. n=0 first, n=1 second. */
    static ItemStack filterStack(Rig r, int n) {
        if (r.fluid) {
            return new ItemStack(n == 0 ? Items.WATER_BUCKET : Items.LAVA_BUCKET);
        }
        return new ItemStack(n == 0 ? Items.COBBLESTONE : Items.DIRT);
    }

    static void setFilters(Rig r, int slotA, ItemStack a, int slotB, ItemStack b) {
        var filters = r.bc ? r.bcDiamond().filters : r.ours().filters;
        for (int s = 0; s < filters.getSlots(); s++) {
            filters.setStackInSlot(s, ItemStack.EMPTY);
        }
        if (slotA >= 0) {
            filters.setStackInSlot(slotA, a.copy());
        }
        if (slotB >= 0) {
            filters.setStackInSlot(slotB, b.copy());
        }
    }

    static void setMode(Rig r, int unused, int mode) {
        if (r.bc) {
            r.bcDiamond().filterMode = PipeBehaviourWoodDiamond.FilterMode.get(mode);
        } else {
            r.ours().filterMode = FilterMode.get(mode);
        }
    }

    static Rig buildRig(ServerLevel w, String name, boolean fluid, boolean bc, int index) throws Exception {
        BlockPos pipePos = ORIGIN.offset(index * 8, 0, 0);
        BlockPos source = pipePos.west();
        BlockPos sink = pipePos.east();
        Rig rig = new Rig(name, fluid, bc, source, pipePos);
        for (BlockPos p : BlockPos.betweenClosed(pipePos.offset(-3, -3, -3), pipePos.offset(3, 3, 3))) {
            w.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        w.setBlock(source, fluid ? BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState() : Blocks.CHEST.defaultBlockState(), 3);
        ItemStack pipeStack;
        if (bc) {
            pipeStack = new ItemStack(fluid ? BCTransportItems.PIPE_FLUID_DIAWOOD.get() : BCTransportItems.PIPE_ITEM_DIAWOOD.get());
        } else {
            pipeStack = new ItemStack(fluid ? EngineeredPipes.DIAMOND_FLUID.get() : EngineeredPipes.DIAMOND_ITEM.get());
        }
        rig.pipe = placePipe(w, pipePos, pipeStack);
        placePipe(w, sink, new ItemStack(fluid ? BCTransportItems.PIPE_FLUID_VOID.get() : BCTransportItems.PIPE_ITEM_VOID.get()));
        if (bc) {
            Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
            for (Direction d : sides) {
                BlockPos ep = pipePos.relative(d);
                w.setBlock(ep.relative(d), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                Block engineBlock = BCCoreBlocks.ENGINE_BC8.get();
                BlockState st = engineBlock.defaultBlockState().setValue(((BlockEngine_BC8) engineBlock).getEngineProperty(), EnumEngineType.WOOD);
                w.setBlock(ep, st, 3);
                if (w.getBlockEntity(ep) instanceof TileEngineBase_BC8 engine) {
                    engine.onPlacedBy(placer, new ItemStack(item("buildcraftcore:engine_redstone")));
                    engine.preferDirectionOnPlacement(d.getOpposite());
                    engine.rotateIfInvalid();
                    engine.neighbourBlockChanged(w.getBlockState(ep), ep.relative(d), false);
                }
            }
        }
        for (BlockPos p : new BlockPos[] {pipePos, sink}) {
            if (w.getBlockEntity(p) instanceof TilePipeHolder t) {
                t.neighbourBlockChanged(w.getBlockState(p), p, false);
                t.update();
            }
        }
        return rig;
    }

    static TilePipeHolder placePipe(ServerLevel w, BlockPos pos, ItemStack pipe) {
        w.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (!(w.getBlockEntity(pos) instanceof TilePipeHolder tile)) {
            return null;
        }
        tile.onPlacedBy(placer, pipe);
        return tile;
    }

    /** Keep the source stocked with both kinds; returns what was taken, per kind. */
    static final Map<Rig, long[]> taken = new java.util.HashMap<>();

    static boolean primed = false;

    static void refill(Rig r, boolean both) {
        long[] t = taken.computeIfAbsent(r, k -> new long[2]);
        if (!(level.getBlockEntity(r.source) instanceof ChestBlockEntity chest)) {
            return;
        }
        int cobble = 0, dirt = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack s = chest.getItem(i);
            if (s.is(Items.COBBLESTONE)) cobble += s.getCount();
            if (s.is(Items.DIRT)) dirt += s.getCount();
        }
        if (primed) {
            t[0] += (both ? chestTarget : 0) - cobble;
            t[1] += chestTarget - dirt;
        }
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, ItemStack.EMPTY);
        }
        int slot = 0;
        if (both) {
            for (int k = 0; k < chestTarget / 64; k++) chest.setItem(slot++, new ItemStack(Items.COBBLESTONE, 64));
        }
        for (int k = 0; k < chestTarget / 64; k++) chest.setItem(slot++, new ItemStack(Items.DIRT, 64));
    }

    static final int chestTarget = 256;

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!running) {
            return;
        }
        tick++;
        if (phase == 0) {
            // Phase A sources: items = cobble + dirt; fluids handled by fluid rigs below.
            for (Rig r : rigs) {
                if (!r.fluid) {
                    refill(r, true);
                }
            }
            fluidTick(true);
            if (tick >= PHASE_TICKS) {
                evaluateA();
                startPhaseB();
            }
        } else if (phase == 1) {
            for (Rig r : rigs) {
                if (!r.fluid) {
                    refill(r, false);
                }
            }
            fluidTick(false);
            if (tick >= PHASE_TICKS * 2) {
                running = false;
                evaluateB();
                try {
                    phantomPacketChecks();
                } catch (Throwable t) {
                    failures++;
                    t.printStackTrace();
                    log("FAIL phantom packet checks threw " + t);
                }
                finish(event.getServer());
            }
        }
    }

    // Fluids: a tank holds one fluid. Phase A: water tanks for whitelist/blacklist/off; round robin rigs alternate?
    // Simpler and exact: each fluid rig's source tank is filled with water in phase A and lava in phase B.
    static final Map<Rig, Long> fluidTaken = new java.util.HashMap<>();
    static Fluid phaseFluid = Fluids.WATER;

    static void fluidTick(boolean phaseANow) {
        for (Rig r : rigs) {
            if (!r.fluid) continue;
            if (!(level.getBlockEntity(r.source) instanceof TileTank tank)) continue;
            FluidStack have = tank.tank.getFluid();
            if (!have.isEmpty() && have.getFluid() != phaseFluid) {
                tank.tank.setFluid(FluidStack.EMPTY);
                have = FluidStack.EMPTY;
            }
            int amount = have.isEmpty() ? 0 : have.getAmount();
            if (primed) {
                fluidTaken.merge(r, (long) (fluidTarget - amount), Long::sum);
            }
            int missing = fluidTarget - amount;
            if (missing > 0) {
                tank.tank.fill(new FluidStack(phaseFluid, missing), buildcraft.lib.compat.neoforge263.fluids.IFluidHandler.FluidAction.EXECUTE);
            }
        }
        primed = true;
    }

    static final int fluidTarget = 8000;

    static String describe(Rig r) {
        if (r.fluid) {
            return "fluidTaken=" + fluidTaken.getOrDefault(r, 0L) + "mB(" + phaseFluid + ")";
        }
        long[] t = taken.getOrDefault(r, new long[2]);
        return "cobble=" + t[0] + " dirt=" + t[1];
    }

    static long a0(Rig r) {
        return r.fluid ? fluidTaken.getOrDefault(r, 0L) : taken.getOrDefault(r, new long[2])[0];
    }

    static long a1(Rig r) {
        return r.fluid ? 0 : taken.getOrDefault(r, new long[2])[1];
    }

    static Rig rig(String name) {
        for (Rig r : rigs) if (r.name.equals(name)) return r;
        throw new IllegalArgumentException(name);
    }

    static void evaluateA() {
        for (Rig r : rigs) {
            String extra = "";
            if (!r.bc) {
                PipeBehaviourEngineeredDiamondWood b = r.ours();
                extra = " mode=" + b.filterMode + " cur=" + b.currentFilter + " valid=" + b.filterValid + " pulses=" + b.pulses
                    + " facing=" + b.getCurrentDir();
            } else if (r.pipe.getPipe().getBehaviour() instanceof PipeBehaviourWood bw) {
                extra = " facing=" + bw.getCurrentDir();
            }
            log("INFO phaseA " + r.name + " " + describe(r) + extra);
        }
        for (String k : new String[] {"item", "fluid"}) {
            for (String m : new String[] {"whitelist", "blacklist", "rr_skip", "rr_block"}) {
                Rig o = rig(k + "_ours_" + m), b = rig(k + "_bc_" + m);
                boolean same;
                if (k.equals("item")) {
                    // Same kinds extracted (both, only one, or none), allowing for rate differences.
                    same = (a0(o) > 0) == (a0(b) > 0) && (a1(o) > 0) == (a1(b) > 0);
                } else {
                    same = (a0(o) > 0) == (a0(b) > 0);
                }
                check(same, k + "_" + m + "_phaseA_matches_bc", "ours " + describe(o) + " | bc " + describe(b));
            }
            Rig wl = rig(k + "_ours_whitelist");
            check(a0(wl) > 0 && a1(wl) == 0, k + "_whitelist_only_listed", describe(wl));
            Rig bl = rig(k + "_ours_blacklist");
            if (k.equals("item")) {
                check(a1(bl) > 0 && a0(bl) == 0, k + "_blacklist_excludes_listed", describe(bl));
            } else {
                check(a0(bl) == 0, k + "_blacklist_blocks_listed_fluid", describe(bl));
            }
            Rig off = rig(k + "_ours_off");
            check(a0(off) == 0 && a1(off) == 0, k + "_off_extracts_nothing", describe(off));
        }
    }

    /** Phase B: the listed first filter (cobblestone / water) is gone from the source; only dirt / lava remain. */
    static void startPhaseB() {
        phase = 1;
        phaseFluid = Fluids.LAVA;
        primed = false;
        for (Rig r : rigs) {
            taken.put(r, new long[2]);
            fluidTaken.put(r, 0L);
            if (!r.fluid && level.getBlockEntity(r.source) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, ItemStack.EMPTY);
            }
        }
        log("INFO phase B start: source has only dirt / lava");
    }

    static void evaluateB() {
        for (Rig r : rigs) {
            log("INFO phaseB " + r.name + " " + describe(r));
        }
        for (String k : new String[] {"item", "fluid"}) {
            for (String m : new String[] {"whitelist", "blacklist", "rr_skip", "rr_block"}) {
                Rig o = rig(k + "_ours_" + m), b = rig(k + "_bc_" + m);
                boolean same = k.equals("item") ? (a1(o) > 0) == (a1(b) > 0) : (a0(o) > 0) == (a0(b) > 0);
                check(same, k + "_" + m + "_phaseB_matches_bc", "ours " + describe(o) + " | bc " + describe(b));
            }
            Rig skip = rig(k + "_ours_rr_skip"), block = rig(k + "_ours_rr_block");
            if (k.equals("item")) {
                check(a1(skip) > 0 && a0(skip) == 0, "item_rr_skip_skips_missing_filter", describe(skip));
                Rig blk = rig(k + "_ours_rr_block");
                check(a1(blk) == 0, "item_rr_block_waits_for_missing_filter", describe(blk));
            }
            Rig off = rig(k + "_ours_off");
            check(a0(off) == 0 && a1(off) == 0, k + "_off_extracts_nothing_phaseB", describe(off));
            log("INFO " + k + " rr_block phaseB " + describe(block));
        }
    }

    /** Server side of JEI ghost dragging: the packet sets phantom filter slots only in the open, valid menu. */
    static void phantomPacketChecks() {
        Rig itemRig = rig("item_ours_whitelist"), fluidRig = rig("fluid_ours_whitelist");
        PipeBehaviourEngineeredDiamondWood item = itemRig.ours(), fluid = fluidRig.ours();
        placer.snapTo(itemRig.pipePos.getX() + 0.5, itemRig.pipePos.getY(), itemRig.pipePos.getZ() + 1.5);
        placer.containerMenu = new EngineeredDiamondPipeMenu(7, placer.getInventory(), item);
        AbstractContainerMenu menu = placer.containerMenu;
        int id = menu.containerId;
        check(menu instanceof EngineeredDiamondPipeMenu, "packet_menu_open", String.valueOf(menu));
        int phantom = -1, playerSlot = -1;
        for (int i = 0; i < menu.slots.size(); i++) {
            if (phantom < 0 && menu.slots.get(i) instanceof buildcraft.lib.gui.slot.SlotPhantom ph && ph.handlerIndex == 5) phantom = i;
            if (playerSlot < 0 && !(menu.slots.get(i) instanceof buildcraft.lib.gui.slot.SlotPhantom)) playerSlot = i;
        }
        boolean ok = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, phantom, new ItemStack(Items.DIAMOND, 7));
        check(ok && item.filters.getStackInSlot(5).getItem() == Items.DIAMOND && item.filters.getStackInSlot(5).getCount() == 1,
            "packet_sets_phantom_filter", "ok=" + ok + " slot5=" + item.filters.getStackInSlot(5));
        boolean wrongId = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id + 1, phantom, new ItemStack(Items.DIRT));
        check(!wrongId && item.filters.getStackInSlot(5).getItem() == Items.DIAMOND, "packet_rejects_wrong_menu_id", "applied=" + wrongId);
        boolean notPhantom = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, playerSlot, new ItemStack(Items.DIRT));
        check(!notPhantom, "packet_rejects_non_phantom_slot", "applied=" + notPhantom + " slot=" + playerSlot);
        boolean outOfRange = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, 9999, new ItemStack(Items.DIRT))
            || com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, -1, new ItemStack(Items.DIRT));
        check(!outOfRange, "packet_rejects_slot_out_of_range", "applied=" + outOfRange);
        boolean empty = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, phantom, ItemStack.EMPTY);
        check(!empty && item.filters.getStackInSlot(5).getItem() == Items.DIAMOND, "packet_rejects_empty_stack", "applied=" + empty);
        placer.containerMenu = placer.inventoryMenu;
        boolean closed = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, id, phantom, new ItemStack(Items.DIRT));
        check(!closed && item.filters.getStackInSlot(5).getItem() == Items.DIAMOND, "packet_rejects_closed_menu", "applied=" + closed);

        // BuildCraft's own diamond wooden fluid pipe GUI: a fluid stored as its bucket.
        placer.snapTo(fluidRig.pipePos.getX() + 0.5, fluidRig.pipePos.getY(), fluidRig.pipePos.getZ() + 1.5);
        placer.containerMenu = new EngineeredDiamondPipeMenu(8, placer.getInventory(), fluid);
        menu = placer.containerMenu;
        int fphantom = -1;
        for (int i = 0; i < menu.slots.size(); i++) {
            if (menu.slots.get(i) instanceof buildcraft.lib.gui.slot.SlotPhantom ph && ph.handlerIndex == 2) { fphantom = i; break; }
        }
        boolean fok = com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, menu.containerId, fphantom, new ItemStack(Items.LAVA_BUCKET));
        check(fok && fluid.filters.getStackInSlot(2).getItem() == Items.LAVA_BUCKET, "packet_sets_fluid_filter_bucket",
            "ok=" + fok + " slot2=" + fluid.filters.getStackInSlot(2));
        placer.containerMenu = placer.inventoryMenu;

        // BuildCraft diamond wooden pipe screen's menu (BC's own filter pipe).
        Rig bc = rig("item_bc_whitelist");
        if (bc.pipe.getPipe().getBehaviour() instanceof PipeBehaviourWoodDiamond bcBehaviour) {
            placer.snapTo(bc.pipePos.getX() + 0.5, bc.pipePos.getY(), bc.pipePos.getZ() + 1.5);
            placer.containerMenu = new buildcraft.transport.container.ContainerDiamondWoodPipe(9, placer.getInventory(), bcBehaviour.filters, bcBehaviour);
            menu = placer.containerMenu;
            int bphantom = -1, bindex = -1;
            for (int i = 0; i < menu.slots.size(); i++) {
                if (menu.slots.get(i) instanceof buildcraft.lib.gui.slot.SlotPhantom ph) { bphantom = i; bindex = ph.handlerIndex; break; }
            }
            boolean bok = bphantom >= 0 && com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload.apply(placer, menu.containerId, bphantom, new ItemStack(Items.GOLD_INGOT));
            ItemStack stored = bok ? ((buildcraft.lib.gui.slot.SlotPhantom) menu.slots.get(bphantom)).getItem() : ItemStack.EMPTY;
            check(menu instanceof buildcraft.transport.container.ContainerDiamondWoodPipe && bok && stored.getItem() == Items.GOLD_INGOT,
                "packet_sets_bc_diamond_wood_filter", "menu=" + menu.getClass().getSimpleName() + " ok=" + bok + " stored=" + stored + " handlerIndex=" + bindex);
            placer.containerMenu = placer.inventoryMenu;
        } else {
            check(false, "packet_sets_bc_diamond_wood_filter", "BC pipe is not a MenuProvider");
        }
    }

    static void finish(MinecraftServer srv) {
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
    }
}
