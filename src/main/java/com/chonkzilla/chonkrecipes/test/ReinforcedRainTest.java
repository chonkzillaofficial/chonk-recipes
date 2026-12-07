package com.chonkzilla.chonkrecipes.test;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Headless proof that IC2R reinforced / construction-foam family blocks, and
 * Chonk's matching variants, now sit on the MOTION_BLOCKING heightmap so rain,
 * snow and lightning stop at the roof. Enabled with {@code -Dchonk.test=rain}.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class ReinforcedRainTest {
    static int failures = 0;
    static int passes = 0;

    static void log(String s) {
        System.out.println("CHONKTEST RAIN " + s);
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
        if (!"rain".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        failures = 0;
        passes = 0;
        try {
            run(srv);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        }
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
    }

    static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(h -> h.value()).orElse(null);
    }

    static List<String> family() {
        List<String> ids = new ArrayList<>();
        ids.add("ic2r:reinforced_glass");
        ids.add("ic2r:reinforced_stone");
        ids.add("ic2r:reinforced_door");
        ids.add("ic2r:foam");
        String[] colors = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
        };
        for (String c : colors) {
            ids.add("ic2r:" + c + "_wall");
        }
        ids.add("ic2r:obscured_wall");
        ids.add("chonk_recipes:tinted_reinforced_glass");
        ids.add("chonk_recipes:reinforced_glass_pane");
        for (String c : colors) {
            ids.add("chonk_recipes:" + c + "_reinforced_glass");
            ids.add("chonk_recipes:" + c + "_reinforced_glass_pane");
        }
        ids.add("chonk_recipes:smooth_reinforced_stone");
        ids.add("chonk_recipes:polished_reinforced_stone");
        ids.add("chonk_recipes:reinforced_stone_bricks");
        ids.add("chonk_recipes:mossy_reinforced_stone_bricks");
        ids.add("chonk_recipes:reinforced_stone_tiles");
        ids.add("chonk_recipes:cracked_reinforced_stone_bricks");
        ids.add("chonk_recipes:chiseled_reinforced_stone_bricks");
        // Already covered via #minecraft:stairs / slabs / walls, but prove a sample.
        ids.add("chonk_recipes:reinforced_stone_stairs");
        ids.add("chonk_recipes:reinforced_stone_slab");
        ids.add("chonk_recipes:reinforced_stone_wall");
        return ids;
    }

    static void run(MinecraftServer srv) {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        // Sanity: vanilla glass is in the 26.3 motion tag and must already stop the heightmap.
        Block vanillaGlass = Blocks.GLASS;
        check(vanillaGlass.defaultBlockState().is(BlockTags.BLOCKS_MOTION),
            "vanilla_glass_in_blocks_motion", "");
        check(vanillaGlass.defaultBlockState().is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP),
            "vanilla_glass_in_heightmap_tag", "");

        Block icGlass = block("ic2r:reinforced_glass");
        Block icStone = block("ic2r:reinforced_stone");
        check(icGlass != null && icStone != null, "ic2r_blocks_present",
            "glass=" + icGlass + " stone=" + icStone);

        // IC2R glass keeps collision (players can walk on it). Rain failed only because
        // the block was missing from #minecraft:blocks_motion_no_leaves.
        if (icGlass != null) {
            check(!icGlass.defaultBlockState().getCollisionShape(w, BlockPos.ZERO).isEmpty(),
                "ic2r_glass_collision_shape_nonempty", "");
        }
        if (icStone != null) {
            check(!icStone.defaultBlockState().getCollisionShape(w, BlockPos.ZERO).isEmpty(),
                "ic2r_stone_collision_shape_nonempty", "");
        }
        Block foam = block("ic2r:foam");
        if (foam != null) {
            // Wet foam is walk-through (empty collision) but is still a full visual block
            // used as a temporary roof, so it must still sit on the heightmap.
            check(foam.defaultBlockState().getCollisionShape(w, BlockPos.ZERO).isEmpty(),
                "ic2r_foam_collision_empty_walkthrough", "");
        }

        int y = 200;
        int z = 64;
        int x0 = 64;
        // Load a run of chunks so heightmaps update.
        w.getChunk(new BlockPos(x0, y, z));
        w.getChunk(new BlockPos(x0 + 80, y, z));

        // Control: a lone stone block. Heightmap first-available is y+1.
        BlockPos control = new BlockPos(x0 - 2, y, z);
        clearColumn(w, control, y);
        w.setBlock(control, Blocks.STONE.defaultBlockState(), 3);
        int controlH = w.getHeight(Heightmap.Types.MOTION_BLOCKING, control.getX(), control.getZ());
        check(controlH == y + 1, "control_stone_heightmap", "got=" + controlH + " expected=" + (y + 1));

        List<String> ids = family();
        int i = 0;
        for (String id : ids) {
            Block b = block(id);
            if (b == null) {
                check(false, "registered_" + id, "missing");
                i++;
                continue;
            }
            BlockPos pos = new BlockPos(x0 + i * 2, y, z);
            w.getChunk(pos);
            clearColumn(w, pos, y);

            int expected = y + 1;
            BlockState state = b.defaultBlockState();
            if (b instanceof DoorBlock) {
                w.setBlock(pos, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
                w.setBlock(pos.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
                expected = y + 2;
                state = w.getBlockState(pos.above());
            } else {
                w.setBlock(pos, state, 3);
                state = w.getBlockState(pos);
            }

            check(state.is(BlockTags.BLOCKS_MOTION), "tag_blocks_motion_" + id, "in=" + state.is(BlockTags.BLOCKS_MOTION));
            check(state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP), "tag_heightmap_" + id,
                "in=" + state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP));
            check(state.is(BlockTags.BLOCKS_MOTION_NO_LEAVES), "tag_no_leaves_" + id,
                "in=" + state.is(BlockTags.BLOCKS_MOTION_NO_LEAVES));

            int h = w.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
            int hNoLeaves = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            check(h == expected, "motion_blocking_" + id, "got=" + h + " expected=" + expected);
            check(hNoLeaves == expected, "motion_blocking_no_leaves_" + id,
                "got=" + hNoLeaves + " expected=" + expected);

            // Rain / snow / lightning all read MOTION_BLOCKING. A position under the roof
            // must sit below the heightmap even if skylight still passes through glass.
            BlockPos under = pos.below();
            int heightmapY = w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, under).getY();
            check(heightmapY > under.getY(), "roof_covers_below_" + id,
                "heightmapY=" + heightmapY + " underY=" + under.getY());
            i++;
        }

        // Vanilla glass reference column, same placement method as the IC2R glass.
        BlockPos vg = new BlockPos(x0 + i * 2, y, z);
        clearColumn(w, vg, y);
        w.setBlock(vg, Blocks.GLASS.defaultBlockState(), 3);
        int vgH = w.getHeight(Heightmap.Types.MOTION_BLOCKING, vg.getX(), vg.getZ());
        check(vgH == y + 1, "vanilla_glass_heightmap_reference", "got=" + vgH + " expected=" + (y + 1));
    }

    /** Air out the column so leftover terrain cannot win the heightmap. */
    static void clearColumn(ServerLevel w, BlockPos pos, int roofY) {
        for (int dy = roofY - 8; dy <= roofY + 8; dy++) {
            w.setBlock(new BlockPos(pos.getX(), dy, pos.getZ()), Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
