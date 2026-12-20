package com.chonkzilla.chonkrecipes.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeMenu;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredWood;
import com.mojang.authlib.GameProfile;

import buildcraft.core.BCCoreBlocks;
import buildcraft.core.block.BlockEngine_BC8;
import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileTank;
import buildcraft.lib.engine.TileEngineBase_BC8;
import buildcraft.lib.internal.enums.EnumEngineType;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWood;
import buildcraft.transport.internal.pipe.PipeApi;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Headless rate comparison: a BuildCraft wooden pipe with 4 real redstone engines vs the
 * Engineered Wooden Extraction Pipe (no engines), for items and fluids, measured side by side on
 * a naturally ticking server. Enabled with {@code -Dchonk.test=engpipe}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class EngineeredPipeTest {
    static final BlockPos ORIGIN = new BlockPos(64, 90, 64);
    static final int WINDOW = 400;
    static final int TOTAL_TICKS = Integer.getInteger("chonk.engpipe.ticks", 8000);
    static int failures = 0;
    static int passes = 0;
    static boolean running = false;
    static int tick = 0;
    static ServerLevel level;
    static final List<Rig> rigs = new ArrayList<>();

    static void log(String s) {
        System.out.println("CHONKTEST ENGPIPE " + s);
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
        final BlockPos source;
        final BlockPos pipePos;
        long total = 0;
        long window = 0;
        final List<Long> windows = new ArrayList<>();
        long firstTick = -1;
        TilePipeHolder pipe;
        final List<TileEngineBase_BC8> engines = new ArrayList<>();

        Rig(String name, boolean fluid, BlockPos source, BlockPos pipePos) {
            this.name = name;
            this.fluid = fluid;
            this.source = source;
            this.pipePos = pipePos;
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"engpipe".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        try {
            setup(srv);
            running = true;
            log("INFO setup done, measuring " + TOTAL_TICKS + " ticks in windows of " + WINDOW);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL setup exception " + t);
            finish(srv);
        }
    }

    static void setup(MinecraftServer srv) throws Exception {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        level = w;
        // Forced chunks so block entities (engines, pipes) tick naturally.
        for (int cx = (ORIGIN.getX() - 8) >> 4; cx <= (ORIGIN.getX() + 120) >> 4; cx++) {
            for (int cz = (ORIGIN.getZ() - 8) >> 4; cz <= (ORIGIN.getZ() + 8) >> 4; cz++) {
                w.setChunkForced(cx, cz, true);
            }
        }
        w.getChunkAt(ORIGIN);
        FakePlayer placer = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000076"), "chonk_engpipe_test"));
        placer.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);

        // --- registry / recipe checks ---
        Item engItem = BuiltInRegistries.ITEM.getValue(Identifier.parse("chonk_recipes:engineered_wood_item"));
        Item engFluid = BuiltInRegistries.ITEM.getValue(Identifier.parse("chonk_recipes:engineered_wood_fluid"));
        check(engItem == EngineeredPipes.ITEM.get(), "item_registered", String.valueOf(engItem));
        check(engFluid == EngineeredPipes.FLUID.get(), "fluid_registered", String.valueOf(engFluid));
        for (String kind : new String[] {"item"}) {
            var rec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:engineered_wood_" + kind)));
            check(rec.isPresent(), "recipe_" + kind + "_present", String.valueOf(rec.map(r -> r.id()).orElse(null)));
            Item engine = BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcraftcore:engine_redstone"));
            Item gear = BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcraftcore:gears/gear_iron"));
            Item wood = BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcrafttransport:wood_" + kind));
            List<ItemStack> grid = List.of(
                new ItemStack(engine), new ItemStack(gear), new ItemStack(engine),
                new ItemStack(gear), new ItemStack(wood), new ItemStack(gear),
                new ItemStack(engine), new ItemStack(gear), new ItemStack(engine));
            CraftingInput input = CraftingInput.of(3, 3, grid);
            var match = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w);
            ItemStack out = match.map(h -> h.value().assemble(input)).orElse(ItemStack.EMPTY);
            check(match.isPresent() && out.getItem() == (kind.equals("item") ? engItem : engFluid) && out.getCount() == 1,
                "recipe_" + kind + "_crafts", "matched=" + match.map(h -> h.id().identifier().toString()).orElse("none") + " out=" + out);
            // Wrong centre (stone pipe) must not craft it.
            List<ItemStack> bad = new ArrayList<>(grid);
            bad.set(4, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcrafttransport:stone_" + kind))));
            CraftingInput badInput = CraftingInput.of(3, 3, bad);
            var badMatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, badInput, w);
            check(badMatch.isEmpty() || badMatch.get().value().assemble(badInput).getItem() != out.getItem(),
                "recipe_" + kind + "_needs_wood_pipe", "badMatch=" + badMatch.map(h -> h.id().identifier().toString()).orElse("none"));
        }

        {
            // Fluid: Engineered Wooden Extraction Pipe + 1 Pipe Sealant.
            var rec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:engineered_wood_fluid")));
            check(rec.isPresent(), "recipe_fluid_present", String.valueOf(rec.map(r -> r.id()).orElse(null)));
            Item sealant = BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcrafttransport:waterproof"));
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(engItem), new ItemStack(sealant)));
            var match = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w);
            ItemStack out = match.map(h -> h.value().assemble(input)).orElse(ItemStack.EMPTY);
            check(match.isPresent() && out.getItem() == engFluid && out.getCount() == 1,
                "recipe_fluid_crafts_from_engineered_item_and_sealant", "matched=" + match.map(h -> h.id().identifier().toString()).orElse("none") + " out=" + out);
            PipeApi.FluidTransferInfo info = PipeApi.getFluidTransferInfo(EngineeredPipes.DEFINITION_FLUID);
            check(info != null && info.transferPerTick == 40, "fluid_rate_is_40mb_per_tick", String.valueOf(info == null ? null : info.transferPerTick));
        }

        // --- rigs ---
        rigs.clear();
        rigs.add(buildRig(w, placer, "item_4engines", false, 0, false));
        rigs.add(buildRig(w, placer, "item_engineered", false, 1, true));
        rigs.add(buildRig(w, placer, "fluid_4engines", true, 2, false));
        rigs.add(buildRig(w, placer, "fluid_engineered", true, 3, true));
        rigs.add(buildRig(w, placer, "item_engineered_off", false, 4, true));
        rigs.add(buildRig(w, placer, "fluid_engineered_off", true, 5, true));
        // Diagnostics: is the fluid cap the engines' power, or the pipe's flow with engines attached?
        rigs.add(buildRig(w, placer, "fluid_engineered_idle_engines", true, 6, true, 4, false));
        rigs.add(buildRig(w, placer, "fluid_1engine", true, 7, false, 1, true));
        rigs.add(buildRig(w, placer, "item_engineered_idle_engines", false, 8, true, 4, false));
        rigs.add(buildRig(w, placer, "fluid_2engines", true, 9, false, 2, true));
        // Tick-order diagnostics (block entity creation order decides tick order).
        rigs.add(buildRig(w, placer, "fluid_4engines_enginesfirst", true, 10, false, 4, true, "engines,pipe,sink"));
        rigs.add(buildRig(w, placer, "fluid_4engines_sinkfirst", true, 11, false, 4, true, "sink,pipe,engines"));
        rigs.add(buildRig(w, placer, "fluid_engineered_sinkfirst", true, 12, true, 0, true, "sink,pipe,engines"));
        rigs.add(buildRig(w, placer, "item_4engines_enginesfirst", false, 13, false, 4, true, "engines,pipe,sink"));

        // Turn the ON rigs on through the menu button (same path as the GUI), leave the OFF rigs alone.
        for (Rig r : rigs) {
            if (r.name.endsWith("_engineered") || r.name.endsWith("_idle_engines") || r.name.equals("fluid_engineered_sinkfirst")) {
                PipeBehaviourEngineeredWood b = (PipeBehaviourEngineeredWood) r.pipe.getPipe().getBehaviour();
                check(!b.isEnabled(), r.name + "_default_off", "enabled=" + b.isEnabled());
                EngineeredPipeMenu menu = new EngineeredPipeMenu(1, placer.getInventory(), b);
                boolean handled = menu.clickMenuButton(placer, EngineeredPipeMenu.BUTTON_TOGGLE);
                check(handled && b.isEnabled() && menu.isOn(), r.name + "_menu_toggle_on", "handled=" + handled + " enabled=" + b.isEnabled());
                check(b.getTextureData(null).getTexture(0) == EngineeredPipeGeometry.TEX_INDEX_ON,
                    r.name + "_tex_on", "tex=" + b.getTextureData(null).getTexture(0));
                menu.clickMenuButton(placer, EngineeredPipeMenu.BUTTON_TOGGLE);
                check(!b.isEnabled(), r.name + "_menu_toggle_off", "enabled=" + b.isEnabled());
                check(b.getTextureData(null).getTexture(0) != EngineeredPipeGeometry.TEX_INDEX_ON,
                    r.name + "_tex_off", "tex=" + b.getTextureData(null).getTexture(0));
                menu.clickMenuButton(placer, EngineeredPipeMenu.BUTTON_TOGGLE);
                menu.removed(placer);
                CompoundTag nbt = b.writeToNbt();
                PipeBehaviourEngineeredWood copy = new PipeBehaviourEngineeredWood(r.pipe.getPipe(), nbt);
                check(copy.isEnabled(), r.name + "_nbt_keeps_on", "nbt=" + nbt);
            }
        }

        for (Rig r : rigs) {
            if (r.name.equals("item_engineered") || r.name.equals("fluid_engineered")) {
                checkBulkyCollision(w, r, true);
            }
            if (r.name.equals("item_4engines") || r.name.equals("fluid_4engines")) {
                checkBulkyCollision(w, r, false);
            }
        }
        srv.tickRateManager().requestGameToSprint(TOTAL_TICKS + 200);
    }

    static void checkBulkyCollision(ServerLevel w, Rig r, boolean bulky) {
        VoxelShape shape = w.getBlockState(r.pipePos).getCollisionShape(w, r.pipePos);
        AABB box = shape.bounds();
        // Rigs connect west-east, so Y and Z show the cross-section.
        if (bulky) {
            check(box.minY <= 0.188 && box.maxY >= 0.812 && box.minZ <= 0.188 && box.maxZ >= 0.812
                    && box.minY >= 0.18 && box.maxY <= 0.82,
                r.name + "_bulky_collision", box.toString());
        } else {
            check(box.minY >= 0.24 && box.maxY <= 0.76 && box.minZ >= 0.24 && box.maxZ <= 0.76,
                r.name + "_standard_collision", box.toString());
        }
    }

    static Rig buildRig(ServerLevel w, FakePlayer placer, String name, boolean fluid, int index, boolean engineered) throws Exception {
        return buildRig(w, placer, name, fluid, index, engineered, engineered ? 0 : 4, true);
    }

    static Rig buildRig(ServerLevel w, FakePlayer placer, String name, boolean fluid, int index, boolean engineered, int engineCount, boolean powered) throws Exception {
        return buildRig(w, placer, name, fluid, index, engineered, engineCount, powered, "pipe,sink,engines");
    }

    /** order: comma list of pipe, sink, engines (block entity creation order = tick order). */
    static Rig buildRig(ServerLevel w, FakePlayer placer, String name, boolean fluid, int index, boolean engineered, int engineCount, boolean powered, String order) throws Exception {
        BlockPos pipePos = ORIGIN.offset(index * 8, 0, 0);
        BlockPos source = pipePos.west();
        BlockPos sink = pipePos.east();
        Rig rig = new Rig(name, fluid, source, pipePos);
        for (BlockPos p : BlockPos.betweenClosed(pipePos.offset(-3, -3, -3), pipePos.offset(3, 3, 3))) {
            w.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        if (fluid) {
            w.setBlock(source, BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState(), 3);
        } else {
            w.setBlock(source, Blocks.CHEST.defaultBlockState(), 3);
        }
        ItemStack pipeStack;
        if (engineered) {
            pipeStack = new ItemStack(fluid ? EngineeredPipes.FLUID.get() : EngineeredPipes.ITEM.get());
        } else {
            pipeStack = new ItemStack(fluid ? BCTransportItems.PIPE_FLUID_WOOD.get() : BCTransportItems.PIPE_ITEM_WOOD.get());
        }
        Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
        for (String step : order.split(",")) {
            switch (step) {
                case "pipe" -> rig.pipe = placePipe(w, pipePos, placer, pipeStack);
                case "sink" -> placePipe(w, sink, placer, new ItemStack(fluid ? BCTransportItems.PIPE_FLUID_VOID.get() : BCTransportItems.PIPE_ITEM_VOID.get()));
                case "engines" -> {
                    for (int k = 0; k < engineCount; k++) {
                        Direction d = sides[k];
                        BlockPos ep = pipePos.relative(d);
                        BlockPos rp = ep.relative(d);
                        if (powered) {
                            w.setBlock(rp, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                        }
                        Block engineBlock = BCCoreBlocks.ENGINE_BC8.get();
                        BlockState st = engineBlock.defaultBlockState().setValue(((BlockEngine_BC8) engineBlock).getEngineProperty(), EnumEngineType.WOOD);
                        w.setBlock(ep, st, 3);
                        if (w.getBlockEntity(ep) instanceof TileEngineBase_BC8 engine) {
                            engine.onPlacedBy(placer, new ItemStack(BCCoreItems_engine()));
                            rig.engines.add(engine);
                        }
                    }
                }
                default -> throw new IllegalArgumentException(step);
            }
        }
        for (int k = 0; k < rig.engines.size(); k++) {
            TileEngineBase_BC8 engine = rig.engines.get(k);
            Direction d = sides[k];
            engine.preferDirectionOnPlacement(d.getOpposite());
            engine.rotateIfInvalid();
            engine.neighbourBlockChanged(w.getBlockState(engine.getBlockPos()), engine.getBlockPos().relative(d), false);
        }
        for (BlockPos p : new BlockPos[] {pipePos, sink}) {
            if (w.getBlockEntity(p) instanceof TilePipeHolder t) {
                t.neighbourBlockChanged(w.getBlockState(p), p, false);
                t.update();
            }
        }
        topUp(rig);
        rig.total = 0;
        return rig;
    }

    static Item BCCoreItems_engine() {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse("buildcraftcore:engine_redstone"));
    }

    static TilePipeHolder placePipe(ServerLevel w, BlockPos pos, FakePlayer placer, ItemStack pipe) {
        w.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (!(w.getBlockEntity(pos) instanceof TilePipeHolder tile)) {
            return null;
        }
        tile.onPlacedBy(placer, pipe);
        return tile;
    }

    /** Refill the source and return how much had been drained since the last refill. */
    static long topUp(Rig r) {
        if (r.fluid) {
            if (!(level.getBlockEntity(r.source) instanceof TileTank tank)) {
                return 0;
            }
            int cap = tank.tank.getCapacity();
            int have = tank.tank.getFluid().getAmount();
            int missing = cap - have;
            if (missing > 0) {
                tank.tank.fill(new FluidStack(Fluids.WATER, missing), buildcraft.lib.compat.neoforge263.fluids.IFluidHandler.FluidAction.EXECUTE);
            }
            return missing;
        }
        if (!(level.getBlockEntity(r.source) instanceof ChestBlockEntity chest)) {
            return 0;
        }
        long missing = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack s = chest.getItem(i);
            missing += 64 - (s.isEmpty() ? 0 : s.getCount());
            chest.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        return missing;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (rotationWait > 0) {
            if (--rotationWait == 0) {
                evaluateRotation();
                finish(event.getServer());
            }
            return;
        }
        if (!running) {
            return;
        }
        tick++;
        for (Rig r : rigs) {
            long drained = topUp(r);
            if (drained > 0 && r.firstTick < 0) {
                r.firstTick = tick;
            }
            r.total += drained;
            r.window += drained;
        }
        if (tick % WINDOW == 0) {
            StringBuilder sb = new StringBuilder("WINDOW t=" + tick);
            for (Rig r : rigs) {
                r.windows.add(r.window);
                sb.append(' ').append(r.name).append('=').append(r.window);
                r.window = 0;
            }
            if (!rigs.get(0).engines.isEmpty()) {
                TileEngineBase_BC8 e = rigs.get(0).engines.get(0);
                sb.append(" engineHeatLevel=").append(String.format("%.3f", e.getHeatLevel()))
                    .append(" facing=").append(e.getCurrentFacing()).append(" powered=").append(e.isRedstonePowered);
            }
            log(sb.toString());
        }
        if (tick >= TOTAL_TICKS) {
            running = false;
            evaluate();
        }
    }

    static double steady(Rig r) {
        // Mean of the last third of the windows (engines are warm by then).
        int n = r.windows.size();
        int from = Math.max(0, n - Math.max(1, n / 3));
        long sum = 0;
        for (int i = from; i < n; i++) {
            sum += r.windows.get(i);
        }
        return (double) sum / (n - from) / WINDOW * 20.0;
    }

    static void evaluate() {
        for (Rig r : rigs) {
            String dir = "";
            if (r.pipe != null && r.pipe.getPipe().getBehaviour() instanceof PipeBehaviourWood wood) {
                dir = " facing=" + wood.getCurrentDir();
            }
            if (r.pipe != null && r.pipe.getPipe().getBehaviour() instanceof PipeBehaviourEngineeredWood eng) {
                dir += " pulses=" + eng.pulses + " deliveredMJ=" + String.format("%.2f", eng.deliveredPower / 1_000_000.0);
            }
            log("INFO " + r.name + " total=" + r.total + " firstExtractTick=" + r.firstTick
                + " steadyPerSecond=" + String.format("%.2f", steady(r)) + dir + " windows=" + r.windows);
        }
        Rig itemBase = rigs.get(0), itemEng = rigs.get(1), fluidBase = rigs.get(2), fluidEng = rigs.get(3);
        Rig itemOff = rigs.get(4), fluidOff = rigs.get(5);
        check(itemBase.total > 0, "baseline_item_extracts", "total=" + itemBase.total);
        check(fluidBase.total > 0, "baseline_fluid_extracts", "total=" + fluidBase.total);
        check(itemEng.total > 0, "engineered_item_extracts", "total=" + itemEng.total);
        check(fluidEng.total > 0, "engineered_fluid_extracts", "total=" + fluidEng.total);
        check(itemOff.total == 0, "engineered_item_off_idle", "total=" + itemOff.total);
        check(fluidOff.total == 0, "engineered_fluid_off_idle", "total=" + fluidOff.total);
        double ib = steady(itemBase), ie = steady(itemEng), fb = steady(fluidBase), fe = steady(fluidEng);
        check(ib > 0 && Math.abs(ie - ib) / ib <= 0.10, "item_rate_matches_4_engines",
            String.format("engineered=%.2f/s baseline=%.2f/s ratio=%.3f", ie, ib, ib > 0 ? ie / ib : 0));
        log("INFO fluid rates " + String.format("engineered=%.1f mB/s wooden+4 engines baseline=%.1f mB/s ratio=%.3f", fe, fb, fb > 0 ? fe / fb : 0)
            + " (engineered fluid pipe cap raised from 10 to 40 mB/t, so it is expected to beat the baseline)");
        // No warm-up: the first full window after the pipe starts is already at the steady rate,
        // while the real engines are still cold (they need about 3 minutes).
        double ie2 = itemEng.windows.size() > 1 ? itemEng.windows.get(1) / (double) WINDOW * 20.0 : 0;
        double ib2 = itemBase.windows.size() > 1 ? itemBase.windows.get(1) / (double) WINDOW * 20.0 : 0;
        check(ie > 0 && ie2 >= ie * 0.9, "engineered_item_no_warmup",
            String.format("engineeredSecondWindow=%.2f/s (steady %.2f) baselineSecondWindow=%.2f/s (steady %.2f)", ie2, ie, ib2, ib));
        // Extraction-face marker: only the face the pipe extracts from, only while ON.
        for (Rig r : new Rig[] {itemEng, fluidEng}) {
            PipeBehaviourEngineeredWood b = (PipeBehaviourEngineeredWood) r.pipe.getPipe().getBehaviour();
            String bad = EngineeredPipeTexCheck.verify(b, true);
            check(b.isEnabled() && b.getCurrentDir() != null && bad == null, r.name + "_ring_on_extraction_side_while_on",
                bad == null ? EngineeredPipeTexCheck.describe(b) : bad);
            // A second inventory north of the pipe gives the extraction side somewhere to go;
            // the rotation is checked a few ticks later, once the pipe has seen the new connection.
            level.setBlock(r.pipePos.north(), r.fluid ? BCFactoryBlocks.TANK_BLOCK.get().defaultBlockState() : Blocks.CHEST.defaultBlockState(), 3);
            rotationBefore.put(r, b.getCurrentDir());
        }
        rotationWait = 10;
    }

    static final java.util.Map<Rig, Direction> rotationBefore = new java.util.HashMap<>();
    static int rotationWait;

    static void evaluateRotation() {
        Rig itemEng = rigs.get(1), fluidEng = rigs.get(3);
        Rig itemOff = rigs.get(4), fluidOff = rigs.get(5);
        for (Rig r : new Rig[] {itemEng, fluidEng}) {
            PipeBehaviourEngineeredWood b = (PipeBehaviourEngineeredWood) r.pipe.getPipe().getBehaviour();
            Direction before = rotationBefore.get(r);
            boolean rotated = b.advanceFacing();
            String badRot = EngineeredPipeTexCheck.verify(b, true);
            check(rotated && b.getCurrentDir() != before && badRot == null, r.name + "_ring_follows_rotation",
                "rotated=" + rotated + " " + before + " -> " + b.getCurrentDir() + " " + EngineeredPipeTexCheck.describe(b));
            b.setEnabled(false);
            String badOff = EngineeredPipeTexCheck.verify(b, false);
            check(badOff == null, r.name + "_ring_still_on_extraction_side_when_toggled_off", badOff == null ? EngineeredPipeTexCheck.describe(b) : badOff);
            b.setEnabled(true);
            String badOn = EngineeredPipeTexCheck.verify(b, true);
            check(badOn == null, r.name + "_ring_on_extraction_side_when_toggled_on", badOn == null ? EngineeredPipeTexCheck.describe(b) : badOn);
        }
        for (Rig r : new Rig[] {itemOff, fluidOff}) {
            PipeBehaviourEngineeredWood b = (PipeBehaviourEngineeredWood) r.pipe.getPipe().getBehaviour();
            String bad = EngineeredPipeTexCheck.verify(b, false);
            check(!b.isEnabled() && bad == null, r.name + "_ring_on_extraction_side_while_off", bad == null ? EngineeredPipeTexCheck.describe(b) : bad);
        }
    }

    static void finish(MinecraftServer srv) {
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
    }
}
