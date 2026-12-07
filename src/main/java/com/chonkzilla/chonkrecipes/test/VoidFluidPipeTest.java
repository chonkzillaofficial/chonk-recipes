package com.chonkzilla.chonkrecipes.test;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import buildcraft.lib.internal.core.EnumPipePart;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.pipe.flow.PipeFlowFluids;
import buildcraft.transport.tile.TilePipeHolder;

import me.kenny.ic2r.core.ref.Ic2rFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * Headless proof that BuildCraft CE void fluid pipes delete fluid instead of
 * filling up. Enabled with {@code -Dchonk.test=voidpipe}. Excluded from the
 * production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class VoidFluidPipeTest {
    static final BlockPos ORIGIN = new BlockPos(48, 80, 48);
    static int failures = 0;
    static int passes = 0;

    static void log(String s) {
        System.out.println("CHONKTEST VOIDPIPE " + s);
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

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"voidpipe".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        failures = 0;
        passes = 0;
        try {
            run(srv.getLevel(Level.OVERWORLD));
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        }
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
        if (failures > 0) {
            throw new RuntimeException("VOIDPIPE test failures=" + failures);
        }
    }

    static void run(ServerLevel w) throws Exception {
        w.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SIMULATION, new ChunkPos(ORIGIN.getX() >> 4, ORIGIN.getZ() >> 4), 4);
        w.getChunkAt(ORIGIN);
        check(ModList.get().isLoaded("buildcrafttransport"), "bc_transport_loaded",
            "loaded=" + ModList.get().isLoaded("buildcrafttransport"));
        check(ModList.get().isLoaded("ic2r"), "ic2r_loaded", "loaded=" + ModList.get().isLoaded("ic2r"));

        FakePlayer placer = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000024"), "chonk_voidpipe_test"));
        placer.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);

        Fluid water = Fluids.WATER;
        check(water != null && water != Fluids.EMPTY, "water_fluid", String.valueOf(water));

        Fluid hydrogen = hydrogenFluid();
        check(hydrogen != null && hydrogen != Fluids.EMPTY, "hydrogen_fluid",
            hydrogen == null ? "missing" : BuiltInRegistries.FLUID.getKey(hydrogen).toString());
        if (hydrogen != null) {
            FluidType type = hydrogen.getFluidType();
            log("INFO hydrogen density=" + type.getDensity() + " lighterThanAir=" + type.isLighterThanAir()
                + " viscosity=" + type.getViscosity());
        }

        // Direct proof: fluid sitting in a void pipe side section must be destroyed
        // by moveToCenter / onTick, not refunded back into the same section.
        runDirect(w, placer, water, "water");
        if (hydrogen != null) {
            runDirect(w, placer, hydrogen, "hydrogen");
        }

        // Integration proof matching the in-game setup: cobble fluid pipe into void.
        runPiped(w, placer, water, "water");
        if (hydrogen != null) {
            runPiped(w, placer, hydrogen, "hydrogen");
        }
    }

    static Fluid hydrogenFluid() {
        try {
            if (Ic2rFluids.HYDROGEN != null && Ic2rFluids.HYDROGEN.still() != null) {
                return Ic2rFluids.HYDROGEN.still();
            }
        } catch (Throwable t) {
            log("INFO Ic2rFluids.HYDROGEN lookup failed: " + t);
        }
        return BuiltInRegistries.FLUID.get(Identifier.parse("ic2r:hydrogen")).map(h -> h.value()).orElse(null);
    }

    static void runDirect(ServerLevel w, FakePlayer placer, Fluid fluid, String name) throws Exception {
        BlockPos pos = ORIGIN.offset(0, name.equals("water") ? 0 : 2, 0);
        TilePipeHolder tile = placePipe(w, pos, placer, new ItemStack(BCTransportItems.PIPE_FLUID_VOID.get()));
        check(tile != null && tile.getPipe() != null && tile.getPipe().getFlow() instanceof PipeFlowFluids,
            name + "_direct_placed", tile == null ? "no tile" : String.valueOf(tile.getPipe()));
        if (tile == null || !(tile.getPipe().getFlow() instanceof PipeFlowFluids flow)) {
            return;
        }
        int inserted = fillCenterOverTime(tile, flow, new FluidStack(fluid, 1000), 20);
        check(inserted > 0, name + "_direct_inserted", "inserted=" + inserted);
        mature(tile, 20);
        int matured = totalFluid(flow);
        check(matured > 0, name + "_direct_loaded", "inserted=" + inserted + " loaded=" + matured);
        moveCenterToSide(flow, Direction.WEST);
        check(sectionAmount(flow, null) == 0 && sectionAmount(flow, Direction.WEST) == matured,
            name + "_direct_in_side", "center=" + sectionAmount(flow, null) + " west=" + sectionAmount(flow, Direction.WEST));
        for (int i = 0; i < 40; i++) {
            tile.update();
        }
        int after = totalFluid(flow);
        check(after == 0 && !flow.doesContainFluid(), name + "_direct_voided", "remaining=" + after + " started=" + matured);
        int entitiesBefore = countNearbyEntities(w, pos);
        w.destroyBlock(pos, true);
        int leftover = 0;
        if (w.getBlockEntity(pos) instanceof TilePipeHolder leftoverTile
            && leftoverTile.getPipe() != null
            && leftoverTile.getPipe().getFlow() instanceof PipeFlowFluids leftoverFlow) {
            leftover = totalFluid(leftoverFlow);
        }
        int spawned = countNearbyEntities(w, pos) - entitiesBefore;
        check(leftover == 0, name + "_direct_break_no_pipe_fluid", "leftover=" + leftover);
        check(spawned <= 1, name + "_direct_break_no_fluid_spill",
            "extraEntities=" + spawned + " (the pipe item itself is allowed)");
        cleanup(w, pos);
    }

    static void runPiped(ServerLevel w, FakePlayer placer, Fluid fluid, String name) throws Exception {
        BlockPos cobblePos = ORIGIN.offset(4, name.equals("water") ? 0 : 2, 0);
        BlockPos voidPos = cobblePos.east();
        TilePipeHolder cobble = placePipe(w, cobblePos, placer, new ItemStack(BCTransportItems.PIPE_FLUID_COBBLE.get()));
        TilePipeHolder voidPipe = placePipe(w, voidPos, placer, new ItemStack(BCTransportItems.PIPE_FLUID_VOID.get()));
        notifyNeighbors(w, cobble, cobblePos);
        notifyNeighbors(w, voidPipe, voidPos);
        for (int i = 0; i < 4; i++) {
            if (cobble != null) {
                cobble.update();
            }
            if (voidPipe != null) {
                voidPipe.update();
            }
        }
        boolean connected = cobble != null && voidPipe != null
            && cobble.getPipe() != null && voidPipe.getPipe() != null
            && cobble.getPipe().isConnected(Direction.EAST)
            && voidPipe.getPipe().isConnected(Direction.WEST);
        check(connected, name + "_piped_connected",
            "cobbleEast=" + (cobble != null && cobble.getPipe() != null && cobble.getPipe().isConnected(Direction.EAST))
                + " voidWest=" + (voidPipe != null && voidPipe.getPipe() != null && voidPipe.getPipe().isConnected(Direction.WEST)));
        if (!connected
            || !(cobble.getPipe().getFlow() instanceof PipeFlowFluids cobbleFlow)
            || !(voidPipe.getPipe().getFlow() instanceof PipeFlowFluids voidFlow)) {
            cleanup(w, cobblePos, voidPos);
            return;
        }
        int inserted = fillCenterOverTime(cobble, cobbleFlow, new FluidStack(fluid, 1000), 20);
        check(inserted > 0, name + "_piped_inserted", "inserted=" + inserted);
        for (int i = 0; i < 400; i++) {
            cobble.update();
            voidPipe.update();
        }
        int cobbleLeft = totalFluid(cobbleFlow);
        int voidLeft = totalFluid(voidFlow);
        check(cobbleLeft == 0 && voidLeft == 0 && !voidFlow.doesContainFluid(),
            name + "_piped_voided", "cobble=" + cobbleLeft + " void=" + voidLeft + " inserted=" + inserted);
        int entitiesBefore = countNearbyEntities(w, voidPos);
        w.destroyBlock(voidPos, true);
        int spawned = countNearbyEntities(w, voidPos) - entitiesBefore;
        check(spawned <= 1, name + "_piped_break_no_fluid_spill", "extraEntities=" + spawned);
        cleanup(w, cobblePos, voidPos);
    }

    static TilePipeHolder placePipe(ServerLevel w, BlockPos pos, FakePlayer placer, ItemStack pipe) {
        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        w.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (!(w.getBlockEntity(pos) instanceof TilePipeHolder tile)) {
            return null;
        }
        tile.onPlacedBy(placer, pipe);
        return tile;
    }

    static void notifyNeighbors(ServerLevel w, TilePipeHolder tile, BlockPos pos) {
        if (tile == null) {
            return;
        }
        tile.neighbourBlockChanged(w.getBlockState(pos), pos, false);
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (w.getBlockEntity(n) instanceof TilePipeHolder other) {
                other.neighbourBlockChanged(w.getBlockState(n), pos, false);
            }
        }
    }

    static int fillCenterOverTime(TilePipeHolder tile, PipeFlowFluids flow, FluidStack want, int attempts) {
        int total = 0;
        for (int i = 0; i < attempts; i++) {
            int left = want.getAmount() - total;
            if (left <= 0) {
                break;
            }
            int filled = flow.insertFluidsForce(want.copyWithAmount(left), Direction.WEST, FluidAction.EXECUTE);
            if (filled > 0) {
                total += filled;
            }
            tile.update();
        }
        return total;
    }

    static void mature(TilePipeHolder tile, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tile.update();
        }
    }

    static void moveCenterToSide(PipeFlowFluids flow, Direction side) throws Exception {
        Object center = section(flow, null);
        Object face = section(flow, side);
        Field amount = center.getClass().getDeclaredField("amount");
        amount.setAccessible(true);
        Field incoming = center.getClass().getDeclaredField("incoming");
        incoming.setAccessible(true);
        Field incomingTotal = center.getClass().getDeclaredField("incomingTotalCache");
        incomingTotal.setAccessible(true);
        Field ticks = face.getClass().getDeclaredField("ticksInDirection");
        ticks.setAccessible(true);
        int a = amount.getInt(center);
        int[] in = (int[]) incoming.get(center);
        int inTotal = incomingTotal.getInt(center);
        amount.setInt(face, a);
        incoming.set(face, in == null ? new int[1] : in.clone());
        incomingTotal.setInt(face, inTotal);
        amount.setInt(center, 0);
        incoming.set(center, in == null ? new int[1] : new int[in.length]);
        incomingTotal.setInt(center, 0);
        ticks.setInt(face, -60);
    }

    static Object section(PipeFlowFluids flow, Direction side) throws Exception {
        Field sectionsF = PipeFlowFluids.class.getDeclaredField("sections");
        sectionsF.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<EnumPipePart, Object> sections = (Map<EnumPipePart, Object>) sectionsF.get(flow);
        return sections.get(side == null ? EnumPipePart.CENTER : EnumPipePart.fromFacing(side));
    }

    static int sectionAmount(PipeFlowFluids flow, Direction side) throws Exception {
        Object s = section(flow, side);
        Field amount = s.getClass().getDeclaredField("amount");
        amount.setAccessible(true);
        Field incomingTotal = s.getClass().getDeclaredField("incomingTotalCache");
        incomingTotal.setAccessible(true);
        return amount.getInt(s);
    }

    static int totalFluid(PipeFlowFluids flow) throws Exception {
        int total = 0;
        total += sectionAmount(flow, null);
        for (Direction d : Direction.values()) {
            total += sectionAmount(flow, d);
        }
        return total;
    }

    static int countNearbyEntities(ServerLevel w, BlockPos pos) {
        int n = 0;
        for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(pos).inflate(3.0))) {
            if (e instanceof ItemEntity || !(e instanceof net.minecraft.world.entity.player.Player)) {
                n++;
            }
        }
        return n;
    }

    static void cleanup(ServerLevel w, BlockPos... positions) {
        for (BlockPos pos : positions) {
            w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(pos).inflate(3.0))) {
                if (!(e instanceof net.minecraft.world.entity.player.Player)) {
                    e.discard();
                }
            }
        }
    }
}
