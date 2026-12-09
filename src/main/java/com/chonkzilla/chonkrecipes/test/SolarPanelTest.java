package com.chonkzilla.chonkrecipes.test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.solar.SolarPanelBlock;
import com.chonkzilla.chonkrecipes.solar.SolarPanelBlockEntity;
import com.chonkzilla.chonkrecipes.solar.SolarPanelTier;
import com.chonkzilla.chonkrecipes.solar.SolarPanels;
import com.mojang.authlib.GameProfile;

import me.kenny.ic2r.api.item.ElectricItem;
import me.kenny.ic2r.api.tile.IEnergyStorage;
import me.kenny.ic2r.api.tile.IWrenchAble;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Dedicated-server proof for the four solar panels: each panel sits on an IC2R MFSU and
 * must deliver its day output in daylight and its night output at night and in rain;
 * an Advanced panel also feeds a BatBox through 3 insulated copper cables; a roofed
 * panel makes nothing; the charge slot charges an RE-Battery; IC2R wrench, Chonk Wrench
 * and pickaxe all return the panel; the four recipes resolve. Enabled with
 * {@code -Dchonk.test=solar}. Excluded from the jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class SolarPanelTest {
    private static final int MEASURE_TICKS = 100;
    private static final int SETTLE_TICKS = 60;
    private static int failures, passes;
    private static int tick = -1;
    private static int phaseStart;
    private static String phase = "setup";
    private static final Map<SolarPanelTier, BlockPos> panelPos = new EnumMap<>(SolarPanelTier.class);
    private static final Map<SolarPanelTier, BlockPos> storagePos = new EnumMap<>(SolarPanelTier.class);
    private static final Map<SolarPanelTier, Long> storageStart = new EnumMap<>(SolarPanelTier.class);
    private static BlockPos cablePanel, batbox, roofedPanel, chargePanel;
    private static long batboxStart;

    static void log(String s) {
        System.out.println("CHONKTEST SOLAR " + s);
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

    static boolean enabled() {
        return "solar".equals(System.getProperty("chonk.test"));
    }

    static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(h -> h.value()).orElseThrow();
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(Identifier.parse(id)).map(h -> h.value()).orElseThrow();
    }

    static void cmd(MinecraftServer srv, String command) {
        srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(), command);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!enabled()) {
            return;
        }
        tick = 0;
        try {
            setup(event.getServer());
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL setup exception " + t);
            finish(event.getServer());
        }
    }

    static long stored(ServerLevel w, BlockPos pos) {
        return w.getBlockEntity(pos) instanceof IEnergyStorage s ? s.getStored() : -1;
    }

    static SolarPanelBlockEntity panel(ServerLevel w, BlockPos pos) {
        return w.getBlockEntity(pos) instanceof SolarPanelBlockEntity be ? be : null;
    }

    static void setup(MinecraftServer srv) {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        for (int cx = 0; cx <= 2; cx++) {
            w.setChunkForced(cx, 0, true);
        }
        cmd(srv, "time set noon");
        cmd(srv, "weather clear 1000000");
        int y = 200;
        Block mfsu = block("ic2r:mfsu");
        int i = 0;
        for (SolarPanelTier tier : SolarPanelTier.values()) {
            BlockPos s = new BlockPos(2 + i * 4, y, 4);
            BlockPos p = s.above();
            w.setBlock(s, mfsu.defaultBlockState(), 3);
            // Point the MFSU's output face north so the panel on top feeds an input face.
            if (mfsu instanceof IWrenchAble wrenchAble) {
                wrenchAble.setFacing(w, s, Direction.NORTH, null);
            }
            w.setBlock(p, SolarPanels.BLOCKS.get(tier).get().defaultBlockState(), 3);
            storagePos.put(tier, s);
            panelPos.put(tier, p);
            i++;
        }
        // Advanced panel -> 3 insulated copper cables -> BatBox (facing away from the cable).
        cablePanel = new BlockPos(2, y + 1, 10);
        w.setBlock(cablePanel, SolarPanels.BLOCKS.get(SolarPanelTier.ADVANCED).get().defaultBlockState(), 3);
        Block cable = block("ic2r:insulated_copper_cable");
        for (int c = 1; c <= 3; c++) {
            w.setBlock(cablePanel.east(c), cable.defaultBlockState(), 3);
        }
        batbox = cablePanel.east(4);
        Block bat = block("ic2r:batbox");
        w.setBlock(batbox, bat.defaultBlockState(), 3);
        if (bat instanceof IWrenchAble wrenchAble) {
            wrenchAble.setFacing(w, batbox, Direction.EAST, null);
        }
        // Roofed panel: stone two blocks above, so no sky.
        roofedPanel = new BlockPos(20, y + 1, 10);
        w.setBlock(roofedPanel, SolarPanels.BLOCKS.get(SolarPanelTier.HYBRID).get().defaultBlockState(), 3);
        w.setBlock(roofedPanel.above(2), Blocks.STONE.defaultBlockState(), 3);
        // Lone Advanced panel with an empty RE-Battery in its charge slot.
        chargePanel = new BlockPos(26, y + 1, 10);
        w.setBlock(chargePanel, SolarPanels.BLOCKS.get(SolarPanelTier.ADVANCED).get().defaultBlockState(), 3);
        panel(w, chargePanel).chargeSlot().setItem(0, new ItemStack(item("ic2r:re_battery")));
        log("setup done mfsu=" + BuiltInRegistries.BLOCK.getKey(mfsu) + " be=" + w.getBlockEntity(storagePos.get(SolarPanelTier.ADVANCED)));
        phase = "day";
        phaseStart = 0;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!enabled() || tick < 0) {
            return;
        }
        MinecraftServer srv = event.getServer();
        tick++;
        try {
            step(srv);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception in " + phase + " " + t);
            finish(srv);
        }
    }

    static void snapshot(ServerLevel w) {
        for (SolarPanelTier tier : SolarPanelTier.values()) {
            storageStart.put(tier, stored(w, storagePos.get(tier)));
        }
        batboxStart = stored(w, batbox);
    }

    static void measure(ServerLevel w, String label, boolean day, int expectedStatus) {
        for (SolarPanelTier tier : SolarPanelTier.values()) {
            long delta = stored(w, storagePos.get(tier)) - storageStart.get(tier);
            int expect = (day ? tier.dayOutput : tier.nightOutput) * MEASURE_TICKS;
            SolarPanelBlockEntity be = panel(w, panelPos.get(tier));
            check(w.getBlockState(storagePos.get(tier)).is(block("ic2r:mfsu")), label + "_" + tier.id + "_mfsu_survives", "");
            // One tick of slack either side for where the energy net packet lands.
            int slack = (day ? tier.dayOutput : tier.nightOutput) * 2;
            check(Math.abs(delta - expect) <= slack, label + "_" + tier.id + "_into_mfsu",
                "delta=" + delta + " expected=" + expect + " over " + MEASURE_TICKS + " ticks (" + (delta / (double) MEASURE_TICKS) + " EU/t)");
            check(be != null && be.status() == expectedStatus, label + "_" + tier.id + "_status",
                "status=" + (be == null ? "null" : be.status()) + " want=" + expectedStatus + " output=" + (be == null ? -1 : be.currentOutput()));
        }
        long bat = stored(w, batbox) - batboxStart;
        int out = (day ? SolarPanelTier.ADVANCED.dayOutput : SolarPanelTier.ADVANCED.nightOutput) * MEASURE_TICKS;
        check(bat > 0 && bat <= out, label + "_advanced_through_3_insulated_copper_cables_into_batbox",
            "delta=" + bat + " panel_made=" + out + " (" + (bat / (double) MEASURE_TICKS) + " EU/t after cable loss)");
        SolarPanelBlockEntity roofed = panel(w, roofedPanel);
        check(roofed != null && roofed.status() == SolarPanelBlockEntity.STATUS_NO_SKY && roofed.currentOutput() == 0 && roofed.generatedTotal() == 0,
            label + "_roofed_panel_makes_nothing", "status=" + (roofed == null ? "null" : roofed.status()) + " generated=" + (roofed == null ? -1 : roofed.generatedTotal()));
    }

    static void step(MinecraftServer srv) {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        int t = tick - phaseStart;
        switch (phase) {
            case "day" -> {
                if (t == SETTLE_TICKS) {
                    snapshot(w);
                } else if (t == SETTLE_TICKS + MEASURE_TICKS) {
                    log("day: isBrightOutside=" + w.isBrightOutside() + " raining=" + w.isRaining());
                    measure(w, "day", true, SolarPanelBlockEntity.STATUS_DAY);
                    ItemStack battery = panel(w, chargePanel).chargeSlot().getItem(0);
                    double charge = ElectricItem.manager.getCharge(battery);
                    check(charge > 0, "charge_slot_charges_re_battery", "charge=" + charge + " of " + ElectricItem.manager.getMaxCharge(battery));
                    cmd(srv, "time set midnight");
                    phase = "night";
                    phaseStart = tick;
                }
            }
            case "night" -> {
                if (t == SETTLE_TICKS) {
                    snapshot(w);
                } else if (t == SETTLE_TICKS + MEASURE_TICKS) {
                    log("night: isBrightOutside=" + w.isBrightOutside() + " raining=" + w.isRaining());
                    measure(w, "night", false, SolarPanelBlockEntity.STATUS_NIGHT);
                    cmd(srv, "time set noon");
                    cmd(srv, "weather rain 1000000");
                    phase = "rain";
                    phaseStart = tick;
                }
            }
            case "rain" -> {
                if (t == SETTLE_TICKS) {
                    snapshot(w);
                } else if (t == SETTLE_TICKS + MEASURE_TICKS) {
                    log("rain: isBrightOutside=" + w.isBrightOutside() + " raining=" + w.isRaining());
                    measure(w, "rain", false, SolarPanelBlockEntity.STATUS_RAIN);
                    cmd(srv, "weather clear 1000000");
                    phase = "tools";
                    phaseStart = tick;
                }
            }
            case "tools" -> {
                checkRecipes(srv, w);
                checkBreaking(w);
                finish(srv);
            }
            default -> {
            }
        }
    }

    static void checkRecipes(MinecraftServer srv, ServerLevel w) {
        Item adv = SolarPanels.ITEMS.get(SolarPanelTier.ADVANCED).get();
        Item hyb = SolarPanels.ITEMS.get(SolarPanelTier.HYBRID).get();
        Item ult = SolarPanels.ITEMS.get(SolarPanelTier.ULTIMATE).get();
        Item qua = SolarPanels.ITEMS.get(SolarPanelTier.QUANTUM).get();
        Item solar = item("ic2r:solar_generator");
        Item glass = item("ic2r:reinforced_glass");
        Item alloy = item("ic2r:alloy");
        Item circuit = item("ic2r:advanced_circuit");
        Item carbon = item("ic2r:carbon_plate");
        Item iridium = item("ic2r:iridium");
        Item lapotron = item("ic2r:lapotron_crystal");
        checkRecipe(srv, w, "advanced_solar_panel", adv, solar, glass, solar, alloy, circuit, alloy, solar, glass, solar);
        checkRecipe(srv, w, "hybrid_solar_panel", hyb, carbon, lapotron, carbon, adv, circuit, adv, adv, item("ic2r:mv_transformer"), adv);
        checkRecipe(srv, w, "ultimate_solar_panel", ult, iridium, lapotron, iridium, hyb, circuit, hyb, hyb, item("ic2r:hv_transformer"), hyb);
        checkRecipe(srv, w, "quantum_solar_panel", qua, iridium, lapotron, iridium, ult, lapotron, ult, ult, item("ic2r:ev_transformer"), ult);
    }

    static void checkRecipe(MinecraftServer srv, ServerLevel w, String name, Item result, Item... grid) {
        Identifier id = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "solar/" + name);
        var holder = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, id));
        check(holder.isPresent(), "recipe_present_" + name, "");
        List<ItemStack> stacks = new ArrayList<>();
        for (Item it : grid) {
            stacks.add(new ItemStack(it));
        }
        CraftingInput input = CraftingInput.of(3, 3, stacks);
        var match = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w);
        boolean ok = match.isPresent() && match.get().id().identifier().equals(id)
            && match.get().value().assemble(input).is(result);
        check(ok, "recipe_matches_" + name, "matched=" + match.map(h -> h.id().identifier().toString()).orElse("none"));
    }

    static final double PREFILL = 1000;

    static void checkBreaking(ServerLevel w) {
        FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000041"), "chonk_solar_test"));
        // tool, tier, whether it must keep the stored energy
        String[][] tools = {
            {"ic2r:wrench", "ultimate", "keep"},
            {"chonk_recipes:chonk_wrench", "quantum", "keep"},
            {"ic2r:wrench", "advanced", "keep"},
            {"minecraft:iron_pickaxe", "hybrid", "lose"},
            {"minecraft:diamond_pickaxe", "ultimate", "lose"},
            {"level.destroyBlock", "quantum", "lose"},
            {"ic2r:wrench", "charge", "keep"},
        };
        int n = 0;
        for (String[] tool : tools) {
            n++;
            boolean keep = tool[2].equals("keep");
            BlockPos pos;
            SolarPanelTier tier;
            if (tool[1].equals("charge")) {
                pos = chargePanel;
                tier = SolarPanelTier.ADVANCED;
            } else {
                tier = SolarPanelTier.valueOf(tool[1].toUpperCase());
                // use a fresh panel so each tool starts from a known buffer; the ones used by the output tests are reused after those ran
                pos = panelPos.get(tier);
            }
            Item expected = SolarPanels.ITEMS.get(tier).get();
            if (w.getBlockState(pos).isAir()) {
                w.setBlock(pos, SolarPanels.BLOCKS.get(tier).get().defaultBlockState(), 3);
                if (tool[1].equals("charge")) {
                    panel(w, pos).chargeSlot().setItem(0, new ItemStack(item("ic2r:re_battery")));
                }
            }
            SolarPanelBlockEntity be = panel(w, pos);
            double fill = Math.min(PREFILL, tier.capacity);
            be.setStored(fill);
            // "level.destroyBlock" stands in for explosions, pistons-and-friends: anything that is not a player with a tool
            boolean noTool = tool[0].equals("level.destroyBlock");
            ItemStack held = noTool ? ItemStack.EMPTY : new ItemStack(item(tool[0]));
            fp.setItemInHand(InteractionHand.MAIN_HAND, held);
            AABB box = new AABB(pos).inflate(2);
            w.getEntitiesOfClass(ItemEntity.class, box).forEach(e -> e.discard());
            boolean destroyed = noTool ? w.destroyBlock(pos, true) : fp.gameMode.destroyBlock(pos);
            List<ItemEntity> drops = w.getEntitiesOfClass(ItemEntity.class, box);
            int panels = 0;
            int batteries = 0;
            ItemStack panelStack = ItemStack.EMPTY;
            for (ItemEntity e : drops) {
                if (e.getItem().is(expected)) {
                    panels += e.getItem().getCount();
                    panelStack = e.getItem().copy();
                }
                if (e.getItem().is(item("ic2r:re_battery"))) {
                    batteries += e.getItem().getCount();
                }
            }
            boolean gone = w.getBlockState(pos).isAir();
            String label = "break_" + tool[1] + "_with_" + tool[0].replace(':', '_').replace('.', '_');
            check(gone && panels == 1, label + "_drops_panel", "destroyed=" + destroyed + " gone=" + gone + " panels=" + panels + " drops=" + drops.size());
            double carried = SolarPanelBlock.storedEnergy(panelStack);
            if (keep) {
                check(Math.abs(carried - fill) < 0.01, label + "_item_keeps_energy", "item=" + carried + " was=" + fill);
                // place it again: the stored energy comes back
                if (w.getBlockState(pos.below()).isAir()) {
                    w.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
                }
                fp.setItemInHand(InteractionHand.MAIN_HAND, panelStack.copy());
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.5, 0), Direction.UP, pos.below(), false);
                var result = panelStack.useOn(new UseOnContext(fp, InteractionHand.MAIN_HAND, hit));
                SolarPanelBlockEntity placed = panel(w, pos);
                check(placed != null && Math.abs(placed.stored() - fill) < 0.01, label + "_placing_restores_energy",
                    "result=" + result + " stored=" + (placed == null ? "no panel" : placed.stored()) + " want=" + fill);
                if (placed != null) {
                    check(placed.tier() == tier, label + "_placed_tier", String.valueOf(placed.tier()));
                }
            } else {
                check(carried == 0 && !panelStack.has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA), label + "_item_loses_energy",
                    "item=" + carried + " hadData=" + panelStack.has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA));
            }
            if (tool[1].equals("charge")) {
                check(batteries == 1, label + "_drops_charge_slot_battery", "batteries=" + batteries);
            }
            // clear drops and the re-placed panel so the next case starts clean
            w.getEntitiesOfClass(ItemEntity.class, box).forEach(e -> e.discard());
        }
        // tooltip number: a wrench-picked-up Quantum item reports what it carries
        ItemStack q = new ItemStack(SolarPanels.ITEMS.get(SolarPanelTier.QUANTUM).get());
        check(SolarPanelBlock.storedEnergy(q) == 0, "plain_panel_item_carries_no_energy", "");
    }

    static void finish(MinecraftServer srv) {
        phase = "done";
        log((failures == 0 ? "ALL PASSED" : "FAILURES=" + failures) + " passes=" + passes);
        srv.halt(false);
    }
}
