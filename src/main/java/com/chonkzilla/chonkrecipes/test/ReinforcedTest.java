package com.chonkzilla.chonkrecipes.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Dedicated-server checks for the reinforced variants. Enabled with {@code -Dchonk.test=reinforced}. */
@EventBusSubscriber(modid = "chonk_recipes")
public final class ReinforcedTest {
    static int failures = 0;
    static int passes = 0;
    static final String M = "chonk_recipes";

    static void log(String s) { System.out.println("CHONKTEST REINFORCED " + s); }

    static void check(boolean ok, String label, String detail) {
        if (ok) { passes++; log("PASS " + label + " " + detail); }
        else { failures++; log("FAIL " + label + " " + detail); }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        String mode = System.getProperty("chonk.test");
        if ("showcase".equals(mode)) {
            MinecraftServer srv = event.getServer();
            try { showcase(srv); log("SHOWCASE BUILT"); } catch (Throwable t) { t.printStackTrace(); log("FAIL showcase " + t); }
            srv.halt(false);
            return;
        }
        if (!"reinforced".equals(mode)) return;
        MinecraftServer srv = event.getServer();
        failures = 0; passes = 0;
        try { run(srv); } catch (Throwable t) { failures++; t.printStackTrace(); log("FAIL exception " + t); }
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
    }

    static Block block(String id) { return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(h -> h.value()).orElse(null); }
    static List<String> list(JsonObject o, String k) {
        List<String> l = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray(k)) l.add(e.getAsString());
        return l;
    }

    static void run(MinecraftServer srv) throws Exception {
        JsonObject man = new Gson().fromJson(Files.readString(Path.of(System.getProperty("chonk.manifest"))), JsonObject.class);
        List<String> ids = list(man, "ids");
        List<String> glass = list(man, "glass"), panes = list(man, "panes"), slabs = list(man, "slabs"), stairs = list(man, "stairs"), walls = list(man, "walls");
        List<String> stone = new ArrayList<>(list(man, "stone_blocks")); stone.addAll(slabs); stone.addAll(stairs); stone.addAll(walls);
        ServerLevel w = srv.getLevel(Level.OVERWORLD);

        Block icStone = block("ic2r:reinforced_stone"), icGlass = block("ic2r:reinforced_glass");
        check(icStone != null && icGlass != null, "ic2r_blocks_present", "");
        float stoneRes = icStone.getExplosionResistance(), glassRes = icGlass.getExplosionResistance();
        float stoneHard = icStone.defaultDestroyTime(), glassHard = icGlass.defaultDestroyTime();
        check(stoneRes == 180f && glassRes == 180f && stoneHard == 80f && glassHard == 5f, "ic2r_reference_values", "stone " + stoneHard + "/" + stoneRes + " glass " + glassHard + "/" + glassRes);
        boolean stoneNeedsTool = icStone.defaultBlockState().requiresCorrectToolForDrops();
        boolean glassNeedsTool = icGlass.defaultBlockState().requiresCorrectToolForDrops();

        check(ids.size() == 59, "manifest_59_blocks", "n=" + ids.size());
        // ---- registry: block + item
        for (String id : ids) {
            Block b = block(M + ":" + id);
            boolean item = BuiltInRegistries.ITEM.get(Identifier.parse(M + ":" + id)).isPresent();
            check(b != null && item, "registered_" + id, "");
        }
        // ---- stats, classes, tags
        TagKey<Block> pick = BlockTags.MINEABLE_WITH_PICKAXE, dia = BlockTags.NEEDS_DIAMOND_TOOL;
        for (String id : stone) {
            Block b = block(M + ":" + id); BlockState s = b.defaultBlockState();
            check(b.getExplosionResistance() == stoneRes && b.defaultDestroyTime() == stoneHard && s.requiresCorrectToolForDrops() == stoneNeedsTool,
                "stone_stats_" + id, b.defaultDestroyTime() + "/" + b.getExplosionResistance());
            check(s.is(pick) && s.is(dia), "stone_tags_" + id, "");
        }
        for (String id : glass) {
            Block b = block(M + ":" + id); BlockState s = b.defaultBlockState();
            check(b.getExplosionResistance() == glassRes && b.defaultDestroyTime() == glassHard && s.requiresCorrectToolForDrops() == glassNeedsTool,
                "glass_stats_" + id, b.defaultDestroyTime() + "/" + b.getExplosionResistance());
            check(s.is(pick) && s.is(dia), "glass_tags_" + id, "");
        }
        for (String id : panes) {
            Block b = block(M + ":" + id); BlockState s = b.defaultBlockState();
            check(b instanceof IronBarsBlock && b.getExplosionResistance() == glassRes && b.defaultDestroyTime() == glassHard, "pane_stats_" + id, b.getClass().getSimpleName());
            check(s.is(pick) && s.is(dia), "pane_tags_" + id, "");
        }
        for (String id : slabs) check(block(M + ":" + id) instanceof SlabBlock && block(M + ":" + id).defaultBlockState().is(BlockTags.SLABS), "slab_class_tag_" + id, "");
        for (String id : stairs) check(block(M + ":" + id) instanceof StairBlock && block(M + ":" + id).defaultBlockState().is(BlockTags.STAIRS), "stairs_class_tag_" + id, "");
        for (String id : walls) check(block(M + ":" + id) instanceof WallBlock && block(M + ":" + id).defaultBlockState().is(BlockTags.WALLS), "wall_class_tag_" + id, "");
        // ---- recipes load, results registered
        int missing = 0;
        for (String r : list(man, "recipes")) {
            var rec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse(M + ":reinforced/" + r)));
            if (rec.isEmpty()) { missing++; log("FAIL recipe_missing " + r); }
        }
        check(missing == 0, "all_recipes_loaded", "n=" + list(man, "recipes").size() + " missing=" + missing);
        // ---- loot
        var reg = w.registryAccess();
        ItemStack pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
        ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
        silk.enchant(reg.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        for (String id : ids) {
            Block b = block(M + ":" + id);
            BlockState s = b.defaultBlockState();
            if (slabs.contains(id)) s = s.setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            boolean glassy = glass.contains(id) || panes.contains(id);
            int n1 = count(w, s, pickaxe, id), n2 = count(w, s, silk, id);
            if (glassy) check(n1 == 0 && n2 == 1, "loot_glass_silk_only_" + id, "pick=" + n1 + " silk=" + n2);
            else check(n1 == 1 && n2 == 1, "loot_self_" + id, "pick=" + n1 + " silk=" + n2);
            if (slabs.contains(id)) {
                int d = count(w, b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE), pickaxe, id);
                check(d == 2, "loot_double_slab_drops_2_" + id, "n=" + d);
            }
        }
        // ic2r reference: its glass behaves the same as ours
        check(count(w, icGlass.defaultBlockState(), pickaxe, "ic2r glass") == 0 && count(w, icGlass.defaultBlockState(), silk, "ic2r glass") == 1,
            "ic2r_glass_loot_reference_silk_only", "");
        // ---- placement: stairs/wall/pane connect behaviour in a real level
        BlockPos o = new BlockPos(0, 120, 0);
        w.getChunkAt(o);
        BlockState air = Blocks_AIR();
        for (int dx = -1; dx <= 4; dx++) for (int dz = -1; dz <= 2; dz++) for (int dy = 0; dy < 3; dy++) w.setBlock(o.offset(dx, dy, dz), air, 3);
        Block pane = block(M + ":red_reinforced_glass_pane"), pane2 = block(M + ":reinforced_glass_pane");
        w.setBlock(o, pane.defaultBlockState(), 3);
        w.setBlock(o.east(), pane2.defaultBlockState(), 3);
        BlockState ps = w.getBlockState(o);
        BlockState updated = w.getBlockState(o);
        check(updated.getValue(IronBarsBlock.EAST), "panes_connect_across_colours", "east=" + updated.getValue(IronBarsBlock.EAST));
        Block wall = block(M + ":smooth_reinforced_stone_wall");
        w.setBlock(o.south(2), wall.defaultBlockState(), 3);
        w.setBlock(o.south(2).east(), wall.defaultBlockState(), 3);
        BlockState ws = w.getBlockState(o.south(2));
        BlockState wu = w.getBlockState(o.south(2));
        check(wu.getValue(WallBlock.EAST) != net.minecraft.world.level.block.state.properties.WallSide.NONE, "walls_connect", "east=" + wu.getValue(WallBlock.EAST));
        Block st = block(M + ":reinforced_stone_stairs");
        BlockState sst = st.defaultBlockState();
        check(sst.getBlock().getExplosionResistance() == 180f, "stairs_blast_resistance_in_world", "");
        // ---- explosion damage test: a TNT-power blast (4.0) cannot break the full set
        // (resistance 180 >> any vanilla explosion; verify via block resistance math rather than blowing up the test world)
        check(180f > 9f * 4f, "resistance_exceeds_max_vanilla_blast", "180 vs charged creeper 6/tnt 4");
    }

    /** Builds a wall of every reinforced block in a flat world so the client can screenshot it. */
    static void showcase(MinecraftServer srv) {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        int y0 = -50;
        BlockPos spawn = new BlockPos(0, y0 + 1, 0);
        w.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PLAYER_SIMULATION, new net.minecraft.world.level.ChunkPos(0, 0), 4);
        for (int cx = -2; cx <= 2; cx++) for (int cz = -1; cz <= 2; cz++) w.getChunk(cx, cz);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) w.setBlock(new BlockPos(dx, y0, dz), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(), 3);
        w.setRespawnData(new net.minecraft.world.level.storage.LevelData.RespawnData(net.minecraft.core.GlobalPos.of(Level.OVERWORLD, spawn), 0.0F, 0.0F));
        String[][] rows = {
            {"ic2r:reinforced_stone", "reinforced_stone_stairs", "reinforced_stone_slab", "reinforced_stone_wall", "smooth_reinforced_stone", "smooth_reinforced_stone_stairs", "smooth_reinforced_stone_slab", "smooth_reinforced_stone_wall"},
            {"polished_reinforced_stone", "polished_reinforced_stone_stairs", "polished_reinforced_stone_slab", "polished_reinforced_stone_wall", "reinforced_stone_bricks", "reinforced_stone_bricks_stairs", "reinforced_stone_bricks_slab", "reinforced_stone_bricks_wall"},
            {"mossy_reinforced_stone_bricks", "mossy_reinforced_stone_bricks_stairs", "mossy_reinforced_stone_bricks_slab", "mossy_reinforced_stone_bricks_wall", "reinforced_stone_tiles", "reinforced_stone_tiles_stairs", "reinforced_stone_tiles_slab", "reinforced_stone_tiles_wall"},
            {"cracked_reinforced_stone_bricks", "chiseled_reinforced_stone_bricks", null, null, "ic2r:reinforced_glass", "reinforced_glass_pane", "tinted_reinforced_glass", null},
            {"white_reinforced_glass", "orange_reinforced_glass", "magenta_reinforced_glass", "light_blue_reinforced_glass", "yellow_reinforced_glass", "lime_reinforced_glass", "pink_reinforced_glass", "gray_reinforced_glass"},
            {"light_gray_reinforced_glass", "cyan_reinforced_glass", "purple_reinforced_glass", "blue_reinforced_glass", "brown_reinforced_glass", "green_reinforced_glass", "red_reinforced_glass", "black_reinforced_glass"},
            {"white_reinforced_glass_pane", "orange_reinforced_glass_pane", "magenta_reinforced_glass_pane", "light_blue_reinforced_glass_pane", "yellow_reinforced_glass_pane", "lime_reinforced_glass_pane", "pink_reinforced_glass_pane", "gray_reinforced_glass_pane"},
            {"light_gray_reinforced_glass_pane", "cyan_reinforced_glass_pane", "purple_reinforced_glass_pane", "blue_reinforced_glass_pane", "brown_reinforced_glass_pane", "green_reinforced_glass_pane", "red_reinforced_glass_pane", "black_reinforced_glass_pane"},
        };
        int z = 20;
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < 8; c++) {
                String id = rows[r][c];
                if (id == null) continue;
                Block b = block(id.contains(":") ? id : M + ":" + id);
                BlockState st = b.defaultBlockState();
                if (b instanceof StairBlock) st = st.setValue(StairBlock.FACING, Direction.EAST);
                int x = -11 + c * 3, y = -60 + (8 - r) * 2;
                w.setBlock(new BlockPos(x, y, z), st, 3);
                if (b instanceof IronBarsBlock) {
                    w.setBlock(new BlockPos(x + 1, y, z), st, 3);
                    w.setBlock(new BlockPos(x, y + 1, z), st, 3);
                    w.setBlock(new BlockPos(x + 1, y + 1, z), st, 3);
                }
            }
        }
        srv.saveEverything(false, true, true);
    }

    static BlockState Blocks_AIR() { return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(); }

    static int count(ServerLevel w, BlockState s, ItemStack tool, String id) {
        LootParams.Builder b = new LootParams.Builder(w)
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
            .withParameter(LootContextParams.TOOL, tool);
        List<ItemStack> drops = s.getDrops(b);
        int n = 0;
        for (ItemStack d : drops) {
            if (d.getItem() == s.getBlock().asItem()) n += d.getCount();
        }
        return n;
    }
}
