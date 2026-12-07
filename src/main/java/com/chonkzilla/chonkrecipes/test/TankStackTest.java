package com.chonkzilla.chonkrecipes.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import buildcraft.factory.BCFactoryBlocks;
import buildcraft.factory.tile.TileTank;
import buildcraft.lib.compat.neoforge263.fluids.IFluidHandler.FluidAction;
import buildcraft.lib.internal.properties.BuildCraftProperties;

import me.kenny.ic2r.core.ref.Ic2rFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * Headless proof of BuildCraft CE tank-column settling after a tank is placed
 * on top of a filled tank. Enabled with {@code -Dchonk.test=tankstack}.
 * Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class TankStackTest {
    static final BlockPos ORIGIN = new BlockPos(80, 80, 80);
    static int failures = 0;
    static int passes = 0;
    static int slot = 0;

    static void log(String s) {
        System.out.println("CHONKTEST TANKSTACK " + s);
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
        if (!"tankstack".equals(System.getProperty("chonk.test"))) {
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
            throw new RuntimeException("TANKSTACK test failures=" + failures);
        }
    }

    static void run(ServerLevel w) throws Exception {
        w.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SIMULATION, new ChunkPos(ORIGIN.getX() >> 4, ORIGIN.getZ() >> 4), 4);
        w.getChunkAt(ORIGIN);
        check(ModList.get().isLoaded("buildcraftfactory"), "bc_factory_loaded",
            "loaded=" + ModList.get().isLoaded("buildcraftfactory"));

        FakePlayer placer = FakePlayerFactory.get(w,
            new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000025"), "chonk_tankstack_test"));
        placer.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);

        List<NamedFluid> fluids = new ArrayList<>();
        fluids.add(named("water", Fluids.WATER, false));
        addIfPresent(fluids, "oil", "buildcraftenergy:oil", false);
        addIfPresent(fluids, "fuel_gaseous", "buildcraftenergy:fuel_gaseous", true);
        Fluid hydrogen = hydrogenFluid();
        if (hydrogen != null) {
            fluids.add(named("hydrogen", hydrogen, true));
        }

        for (NamedFluid nf : fluids) {
            logFluidInfo(nf);
            runPlaceOnFilled(w, placer, nf);
            runFillFromTop(w, placer, nf);
            runDrainFromBottom(w, placer, nf);
            runBreakMiddle(w, placer, nf);
            runPlaceTwoOnFilled(w, placer, nf);
        }
    }

    static void logFluidInfo(NamedFluid nf) {
        FluidType type = nf.fluid.getFluidType();
        log("INFO " + nf.name
            + " id=" + BuiltInRegistries.FLUID.getKey(nf.fluid)
            + " density=" + type.getDensity()
            + " lighterThanAir=" + type.isLighterThanAir()
            + " densityLt0=" + (type.getDensity() < 0)
            + " expectedGas=" + nf.expectGas
            + " typeClass=" + type.getClass().getName());
        if (type.isLighterThanAir() != (type.getDensity() < 0)) {
            log("INFO " + nf.name + " DENSITY_MISMATCH serverUsesLighterThanAir=" + type.isLighterThanAir()
                + " rendererUsesDensityLt0=" + (type.getDensity() < 0) + " density=" + type.getDensity());
        }
    }

    /**
     * The reported bug: fill the bottom tank, then place one empty tank on top.
     * Liquid must stay in the bottom tank; gas must settle in the top tank.
     */
    static void runPlaceOnFilled(ServerLevel w, FakePlayer placer, NamedFluid nf) {
        BlockPos bottom = nextBase();
        BlockPos top = bottom.above();
        TileTank bot = placeTank(w, bottom, placer, false);
        int amount = 4000;
        int filled = bot.tank.fill(new FluidStack(nf.fluid, amount), FluidAction.EXECUTE);
        tickColumn(bot);
        check(filled == amount && bot.tank.getFluidAmount() == amount,
            nf.name + "_place_prefill", "filled=" + filled + " stored=" + bot.tank.getFluidAmount());

        TileTank topTile = placeTank(w, top, placer, true);
        relink(w, bot, topTile, bottom, top);
        tickColumn(bot, topTile);

        int[] amounts = amounts(bot, topTile);
        log("INFO " + nf.name + "_place_on_filled amounts=" + describe(bot, topTile)
            + " connected=" + connectedCount(bot) + "/" + connectedCount(topTile)
            + " lighter=" + isGas(bot));
        if (nf.expectGas) {
            check(amounts[0] == 0 && amounts[1] == amount,
                nf.name + "_place_on_filled_gas_at_top",
                "bottom=" + amounts[0] + " top=" + amounts[1] + " expected top=" + amount);
        } else {
            check(amounts[0] == amount && amounts[1] == 0,
                nf.name + "_place_on_filled_liquid_at_bottom",
                "bottom=" + amounts[0] + " top=" + amounts[1] + " expected bottom=" + amount);
        }
        cleanup(w, bottom, top);
    }

    /**
     * Empty two-tank stack, then fill through the top tile's column handler.
     */
    static void runFillFromTop(ServerLevel w, FakePlayer placer, NamedFluid nf) {
        BlockPos bottom = nextBase();
        BlockPos top = bottom.above();
        TileTank bot = placeTank(w, bottom, placer, false);
        TileTank topTile = placeTank(w, top, placer, true);
        relink(w, bot, topTile, bottom, top);
        tickColumn(bot, topTile);

        int amount = 4000;
        int filled = topTile.fill(new FluidStack(nf.fluid, amount), FluidAction.EXECUTE);
        tickColumn(bot, topTile);
        int[] amounts = amounts(bot, topTile);
        log("INFO " + nf.name + "_fill_from_top filled=" + filled + " amounts=" + describe(bot, topTile));
        check(filled == amount, nf.name + "_fill_from_top_accepted", "filled=" + filled);
        if (nf.expectGas) {
            check(amounts[0] == 0 && amounts[1] == amount,
                nf.name + "_fill_from_top_gas_at_top",
                "bottom=" + amounts[0] + " top=" + amounts[1]);
        } else {
            check(amounts[0] == amount && amounts[1] == 0,
                nf.name + "_fill_from_top_liquid_at_bottom",
                "bottom=" + amounts[0] + " top=" + amounts[1]);
        }
        cleanup(w, bottom, top);
    }

    /**
     * Fill a two-tank stack, then drain through the bottom tile's column handler.
     * Liquids drain from the top of the column first, so a 20000 mB column
     * (16000+4000) should lose the upper 4000 first.
     */
    static void runDrainFromBottom(ServerLevel w, FakePlayer placer, NamedFluid nf) {
        BlockPos bottom = nextBase();
        BlockPos top = bottom.above();
        TileTank bot = placeTank(w, bottom, placer, false);
        TileTank topTile = placeTank(w, top, placer, true);
        relink(w, bot, topTile, bottom, top);
        tickColumn(bot, topTile);

        int total = 20000;
        int filled = bot.fill(new FluidStack(nf.fluid, total), FluidAction.EXECUTE);
        tickColumn(bot, topTile);
        check(filled == total, nf.name + "_drain_prefill", "filled=" + filled + " amounts=" + describe(bot, topTile));

        FluidStack drained = bot.drain(4000, FluidAction.EXECUTE);
        tickColumn(bot, topTile);
        int[] amounts = amounts(bot, topTile);
        int drainedAmt = drained.isEmpty() ? 0 : drained.getAmount();
        log("INFO " + nf.name + "_drain_from_bottom drained=" + drainedAmt + " amounts=" + describe(bot, topTile));
        check(drainedAmt == 4000, nf.name + "_drain_from_bottom_amount", "drained=" + drainedAmt);
        if (nf.expectGas) {
            // Gas sits in the top first; after filling 20000, top is full (16000) and bottom has 4000.
            // Drain of a gas column starts at the bottom of the gas (the lower tanks).
            check(amounts[0] == 0 && amounts[1] == 16000,
                nf.name + "_drain_from_bottom_gas_left_in_top",
                "bottom=" + amounts[0] + " top=" + amounts[1]);
        } else {
            // Liquid sits in the bottom first; 20000 means bottom full, top 4000; drain takes the top 4000.
            check(amounts[0] == 16000 && amounts[1] == 0,
                nf.name + "_drain_from_bottom_liquid_left_in_bottom",
                "bottom=" + amounts[0] + " top=" + amounts[1]);
        }
        cleanup(w, bottom, top);
    }

    /**
     * Three-tank stack with leftover in the middle, then break the middle tank.
     * The bottom and top must no longer share fluid.
     */
    static void runBreakMiddle(ServerLevel w, FakePlayer placer, NamedFluid nf) {
        BlockPos bottom = nextBase();
        BlockPos mid = bottom.above();
        BlockPos top = mid.above();
        TileTank bot = placeTank(w, bottom, placer, false);
        TileTank midTile = placeTank(w, mid, placer, true);
        TileTank topTile = placeTank(w, top, placer, true);
        relink(w, bot, midTile, bottom, mid);
        relink(w, midTile, topTile, mid, top);
        tickColumn(bot, midTile, topTile);

        int total = 20000;
        int filled = bot.fill(new FluidStack(nf.fluid, total), FluidAction.EXECUTE);
        tickColumn(bot, midTile, topTile);
        log("INFO " + nf.name + "_break_middle_before filled=" + filled + " amounts=" + describe(bot, midTile, topTile));
        check(filled == total, nf.name + "_break_middle_prefill", "filled=" + filled);

        int bottomBefore = bot.tank.getFluidAmount();
        int midBefore = midTile.tank.getFluidAmount();
        int topBefore = topTile.tank.getFluidAmount();
        w.destroyBlock(mid, true);
        if (w.getBlockEntity(bottom) instanceof TileTank stillBot) {
            bot = stillBot;
        }
        if (w.getBlockEntity(top) instanceof TileTank stillTop) {
            topTile = stillTop;
        }
        if (bot != null) {
            bot.update();
        }
        if (topTile != null) {
            topTile.update();
        }
        int bottomAfter = bot == null ? -1 : bot.tank.getFluidAmount();
        int topAfter = topTile == null ? -1 : topTile.tank.getFluidAmount();
        log("INFO " + nf.name + "_break_middle_after bottom=" + bottomAfter + " top=" + topAfter
            + " before bottom/mid/top=" + bottomBefore + "/" + midBefore + "/" + topBefore
            + " connectedBottom=" + (bot == null ? -1 : connectedCount(bot))
            + " connectedTop=" + (topTile == null ? -1 : connectedCount(topTile)));
        check(bot != null && topTile != null && connectedCount(bot) == 1 && connectedCount(topTile) == 1,
            nf.name + "_break_middle_disconnected",
            "connectedBottom=" + (bot == null ? -1 : connectedCount(bot))
                + " connectedTop=" + (topTile == null ? -1 : connectedCount(topTile)));
        // The fluid that lived in the remaining tanks should still be there; the middle's fluid may drop.
        if (nf.expectGas) {
            check(topAfter == topBefore,
                nf.name + "_break_middle_gas_stays_in_top",
                "topAfter=" + topAfter + " topBefore=" + topBefore + " bottomAfter=" + bottomAfter);
        } else {
            check(bottomAfter == bottomBefore,
                nf.name + "_break_middle_liquid_stays_in_bottom",
                "bottomAfter=" + bottomAfter + " bottomBefore=" + bottomBefore + " topAfter=" + topAfter);
        }
        cleanup(w, bottom, mid, top);
    }

    /**
     * Place two empty tanks on top of a partially filled tank, in sequence.
     */
    static void runPlaceTwoOnFilled(ServerLevel w, FakePlayer placer, NamedFluid nf) {
        BlockPos bottom = nextBase();
        BlockPos mid = bottom.above();
        BlockPos top = mid.above();
        TileTank bot = placeTank(w, bottom, placer, false);
        int amount = 4000;
        bot.tank.fill(new FluidStack(nf.fluid, amount), FluidAction.EXECUTE);
        tickColumn(bot);

        TileTank midTile = placeTank(w, mid, placer, true);
        relink(w, bot, midTile, bottom, mid);
        tickColumn(bot, midTile);
        TileTank topTile = placeTank(w, top, placer, true);
        relink(w, midTile, topTile, mid, top);
        tickColumn(bot, midTile, topTile);

        int[] amounts = amounts(bot, midTile, topTile);
        log("INFO " + nf.name + "_place_two_on_filled amounts=" + describe(bot, midTile, topTile));
        if (nf.expectGas) {
            check(amounts[0] == 0 && amounts[1] == 0 && amounts[2] == amount,
                nf.name + "_place_two_on_filled_gas_at_top",
                "bottom/mid/top=" + amounts[0] + "/" + amounts[1] + "/" + amounts[2]);
        } else {
            check(amounts[0] == amount && amounts[1] == 0 && amounts[2] == 0,
                nf.name + "_place_two_on_filled_liquid_at_bottom",
                "bottom/mid/top=" + amounts[0] + "/" + amounts[1] + "/" + amounts[2]);
        }
        cleanup(w, bottom, mid, top);
    }

    static TileTank placeTank(ServerLevel w, BlockPos pos, FakePlayer placer, boolean joinedBelow) {
        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        Block tankBlock = BCFactoryBlocks.TANK_BLOCK.get();
        BlockState state = tankBlock.defaultBlockState();
        if (state.hasProperty(BuildCraftProperties.JOINED_BELOW)) {
            state = state.setValue(BuildCraftProperties.JOINED_BELOW, joinedBelow);
        }
        w.setBlock(pos, state, 3);
        if (!(w.getBlockEntity(pos) instanceof TileTank tile)) {
            return null;
        }
        tile.onPlacedBy(placer, new ItemStack(tankBlock));
        return tile;
    }

    static void relink(ServerLevel w, TileTank lower, TileTank upper, BlockPos lowerPos, BlockPos upperPos) {
        if (lower != null) {
            lower.onNeighbourBlockChanged(w.getBlockState(lowerPos), upperPos);
        }
        if (upper != null) {
            upper.onNeighbourBlockChanged(w.getBlockState(upperPos), lowerPos);
        }
        Block tankBlock = BCFactoryBlocks.TANK_BLOCK.get();
        w.neighborChanged(lowerPos, tankBlock, null);
        w.neighborChanged(upperPos, tankBlock, null);
    }

    static void tickColumn(TileTank... tiles) {
        for (int i = 0; i < 20; i++) {
            for (TileTank tile : tiles) {
                if (tile != null) {
                    tile.update();
                }
            }
        }
    }

    static int[] amounts(TileTank... tiles) {
        int[] out = new int[tiles.length];
        for (int i = 0; i < tiles.length; i++) {
            out[i] = tiles[i] == null ? -1 : tiles[i].tank.getFluidAmount();
        }
        return out;
    }

    static String describe(TileTank... tiles) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tiles.length; i++) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(tiles[i] == null ? "null" : tiles[i].tank.getFluidAmount());
        }
        return sb.toString();
    }

    static int connectedCount(TileTank tile) {
        return tile == null ? -1 : tile.getConnectedTanks().size();
    }

    static boolean isGas(TileTank tile) {
        if (tile == null) {
            return false;
        }
        FluidStack fluid = tile.tank.getFluid();
        return !fluid.isEmpty() && fluid.getFluid().getFluidType().isLighterThanAir();
    }

    static BlockPos nextBase() {
        BlockPos pos = ORIGIN.offset(slot * 3, 0, 0);
        slot++;
        return pos;
    }

    static void cleanup(ServerLevel w, BlockPos... positions) {
        for (BlockPos pos : positions) {
            w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    static void addIfPresent(List<NamedFluid> fluids, String name, String id, boolean expectGas) {
        Fluid fluid = BuiltInRegistries.FLUID.get(Identifier.parse(id)).map(h -> h.value()).orElse(null);
        if (fluid != null && fluid != Fluids.EMPTY) {
            fluids.add(named(name, fluid, expectGas));
        } else {
            log("INFO skipped missing fluid " + id);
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

    static NamedFluid named(String name, Fluid fluid, boolean expectGasHint) {
        boolean gas = fluid.getFluidType().isLighterThanAir();
        if (gas != expectGasHint) {
            log("INFO " + name + " expectGas hint was " + expectGasHint + " but isLighterThanAir=" + gas
                + " density=" + fluid.getFluidType().getDensity() + "; using live type");
        }
        return new NamedFluid(name, fluid, gas);
    }

    record NamedFluid(String name, Fluid fluid, boolean expectGas) {
    }
}
