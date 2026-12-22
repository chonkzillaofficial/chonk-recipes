package com.chonkzilla.chonkrecipes.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import java.util.UUID;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;
import com.chonkzilla.chonkrecipes.bc.FilterCopierItem;
import com.chonkzilla.chonkrecipes.bc.FilterExpanderGeometry;
import com.chonkzilla.chonkrecipes.bc.FilterExpanderItem;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredDiamondWood;
import com.chonkzilla.chonkrecipes.bc.PipeUtilities;
import com.chonkzilla.chonkrecipes.bc.SavedPipeFilters;
import com.mojang.authlib.GameProfile;

import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.lib.net.BCNetworkSide;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportPipes;
import buildcraft.transport.internal.pipe.IFlowFluid;
import buildcraft.transport.internal.pipe.IFlowItems;
import buildcraft.transport.internal.pipe.PipeEventFluid;
import buildcraft.transport.internal.pipe.PipeEventItem;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.PipeRegistry;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondFluid;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondItem;
import buildcraft.transport.pipe.behaviour.PipeBehaviourEmzuli;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;
import buildcraft.transport.tile.TilePipeHolder;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Dedicated-server test harness for Filter Expander and Filter Copier.
 * Invoke: ./gradlew runFilterutilTest
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class FilterUtilitiesTest {
    private static final BlockPos ORIGIN = new BlockPos(300, 100, 300);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<String> LINES = new ArrayList<>();
    private static int passed = 0;
    private static int failures = 0;

    private FilterUtilitiesTest() {}

    private static void log(String msg) {
        LINES.add(msg);
        LOGGER.info("[FILTERUTIL] {}", msg);
    }

    private static void check(boolean cond, String name, String detail) {
        if (cond) {
            passed++;
            log("PASS " + name + " | " + detail);
        } else {
            failures++;
            log("FAIL " + name + " | " + detail);
        }
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    private static TilePipeHolder placePipe(ServerLevel level, FakePlayer placer, BlockPos pos, buildcraft.transport.internal.pipe.PipeDefinition def) {
        level.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        TilePipeHolder holder = (TilePipeHolder) level.getBlockEntity(pos);
        holder.onPlacedBy(placer, new ItemStack((Item) PipeRegistry.INSTANCE.getItemForPipe(def)));
        return holder;
    }

    private static UseOnContext clickPipe(ServerLevel level, FakePlayer player, BlockPos pos, ItemStack held, boolean sneak) {
        player.setShiftKeyDown(sneak);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return new UseOnContext(level, player, InteractionHand.MAIN_HAND, held, hit);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"filterutil".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        try {
            runAll(srv);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        } finally {
            log("SUMMARY passed=" + passed + " failed=" + failures);
            try {
                Files.writeString(Path.of("filterutil-result.txt"), String.join("\n", LINES) + "\n");
            } catch (Exception ignored) {}
            srv.halt(false);
        }
    }

    private static void runAll(MinecraftServer srv) throws Exception {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        for (int cx = (ORIGIN.getX() - 16) >> 4; cx <= (ORIGIN.getX() + 64) >> 4; cx++) {
            for (int cz = (ORIGIN.getZ() - 16) >> 4; cz <= (ORIGIN.getZ() + 64) >> 4; cz++) {
                w.setChunkForced(cx, cz, true);
            }
        }
        FakePlayer player = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000097"), "chonk_filterutil_test"));
        player.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);

        // 1. Registry & recipes
        Item expanderItem = item("chonk_recipes:filter_expander");
        Item copierItem = item("chonk_recipes:filter_copier");
        check(expanderItem == PipeUtilities.FILTER_EXPANDER.get(), "expander_registered", String.valueOf(expanderItem));
        check(copierItem == PipeUtilities.FILTER_COPIER.get(), "copier_registered", String.valueOf(copierItem));
        check(new ItemStack(copierItem).getMaxStackSize() == 1, "copier_max_stack_1", "max=" + new ItemStack(copierItem).getMaxStackSize());

        var expRec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:filter_expander")));
        var copRec = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:filter_copier")));
        check(expRec.isPresent(), "expander_recipe_present", String.valueOf(expRec.isPresent()));
        check(copRec.isPresent(), "copier_recipe_present", String.valueOf(copRec.isPresent()));

        for (String circuitId : new String[] {"buildcraftsilicon:redstone_chipset/iron", "ic2r:circuit"}) {
            Item circuit = item(circuitId);
            CraftingInput expIn = CraftingInput.of(3, 3, List.of(
                new ItemStack(Items.GLASS), new ItemStack(Items.DIAMOND), new ItemStack(Items.GLASS),
                new ItemStack(Items.IRON_INGOT), new ItemStack(circuit), new ItemStack(Items.IRON_INGOT),
                new ItemStack(Items.GLASS), new ItemStack(Items.REDSTONE), new ItemStack(Items.GLASS)
            ));
            ItemStack expOut = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, expIn, w)
                .map(h -> h.value().assemble(expIn)).orElse(ItemStack.EMPTY);
            check(circuit != Items.AIR && expOut.getItem() == expanderItem, "expander_crafts_with_" + circuitId.replace('/', '_').replace(':', '_'), String.valueOf(expOut));

            CraftingInput copIn = CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT), ItemStack.EMPTY,
                new ItemStack(Items.IRON_INGOT), new ItemStack(circuit), new ItemStack(Items.IRON_INGOT),
                ItemStack.EMPTY, new ItemStack(Items.PAPER), ItemStack.EMPTY
            ));
            ItemStack copOut = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, copIn, w)
                .map(h -> h.value().assemble(copIn)).orElse(ItemStack.EMPTY);
            check(circuit != Items.AIR && copOut.getItem() == copierItem, "copier_crafts_with_" + circuitId.replace('/', '_').replace(':', '_'), String.valueOf(copOut));
        }

        // 2. Filter Expander: attach, preserve 0..8, reject 2nd, container 78 slots, routing 9..12, NBT, payload, drops
        BlockPos diaPos = ORIGIN;
        TilePipeHolder diaHolder = placePipe(w, player, diaPos, BCTransportPipes.diamondItem);
        PipeBehaviourDiamondItem diaBeh = (PipeBehaviourDiamondItem) diaHolder.getPipe().getBehaviour();
        ExpandedDiamondPipe expView = (ExpandedDiamondPipe) diaBeh;

        // Pre-populate slots 0..8 on all 6 sides
        Item[] seedItems = {Items.STONE, Items.DIRT, Items.OAK_PLANKS, Items.COBBLESTONE, Items.SAND, Items.GRAVEL};
        for (int side = 0; side < 6; side++) {
            for (int col = 0; col < 9; col++) {
                diaBeh.filters.setStackInSlot(side * 9 + col, new ItemStack(seedItems[side], col + 1));
            }
        }
        check(!expView.chonkRecipes$isExpanded() && expView.chonkRecipes$getFiltersPerSide() == 9, "diamond_starts_unexpanded", "perSide=" + expView.chonkRecipes$getFiltersPerSide());

        // Non-sneak click should PASS and not expand
        ItemStack expanderStack = new ItemStack(expanderItem, 2);
        InteractionResult noSneak = expanderStack.onItemUseFirst(clickPipe(w, player, diaPos, expanderStack, false));
        check(noSneak == InteractionResult.PASS && !expView.chonkRecipes$isExpanded() && expanderStack.getCount() == 2,
            "expander_requires_sneak", "res=" + noSneak + " count=" + expanderStack.getCount());

        // Sneak click attaches expander and consumes 1
        InteractionResult attachRes = expanderStack.onItemUseFirst(clickPipe(w, player, diaPos, expanderStack, true));
        check(attachRes.consumesAction() && expView.chonkRecipes$isExpanded() && expanderStack.getCount() == 1,
            "expander_attaches_and_consumes_one", "res=" + attachRes + " expanded=" + expView.chonkRecipes$isExpanded() + " count=" + expanderStack.getCount());
        check(expView.chonkRecipes$getFiltersPerSide() == 13, "expander_adds_4_slots_per_side", "perSide=" + expView.chonkRecipes$getFiltersPerSide());
        check(diaBeh.getTextureIndex(null) == FilterExpanderGeometry.TEX_INDEX_EXPANDED_CENTER, "expander_updates_center_tex_index", "idx=" + diaBeh.getTextureIndex(null));

        // Verify all 54 pre-existing filters in slots 0..8 were preserved
        boolean allPreserved = true;
        for (int side = 0; side < 6; side++) {
            for (int col = 0; col < 9; col++) {
                ItemStack s = expView.chonkRecipes$getFilter(side, col);
                if (!s.is(seedItems[side]) || s.getCount() != col + 1) {
                    allPreserved = false;
                }
            }
        }
        check(allPreserved, "expander_preserves_existing_0_to_8_filters", "all54=" + allPreserved);

        // 2nd expander rejected without consuming
        InteractionResult secondRes = expanderStack.onItemUseFirst(clickPipe(w, player, diaPos, expanderStack, true));
        check(secondRes.consumesAction() && expanderStack.getCount() == 1,
            "expander_rejects_second_install", "res=" + secondRes + " count=" + expanderStack.getCount());

        // Container menu has 78 SlotPhantom slots + 36 player inventory slots = 114
        AbstractContainerMenu menu = diaBeh.createMenu(1, player.getInventory(), player);
        long phantomCount = menu.slots.stream().filter(s -> s instanceof SlotPhantom).count();
        check(phantomCount == 78 && menu.slots.size() == 114, "expanded_container_has_78_phantom_slots",
            "phantom=" + phantomCount + " total=" + menu.slots.size());

        // Write to extra slot via SlotPhantom (side EAST, col 12 -> slot index = EAST.ordinal()*13 + 12)
        int eastExtraSlotIdx = Direction.EAST.ordinal() * 13 + 12;
        Slot eastExtraSlot = menu.slots.get(eastExtraSlotIdx);
        eastExtraSlot.set(new ItemStack(Items.EMERALD));
        check(expView.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12).is(Items.EMERALD),
            "phantom_slot_writes_extra_filter", "slot12=" + expView.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12));

        // Routing check on slots 9..12 (Item Diamond Pipe)
        BlockPos routePos = ORIGIN.offset(4, 0, 0);
        w.setBlock(routePos.east(), Blocks.CHEST.defaultBlockState(), 3);
        w.setBlock(routePos.west(), Blocks.CHEST.defaultBlockState(), 3);
        TilePipeHolder routeHolder = placePipe(w, player, routePos, BCTransportPipes.diamondItem);
        routeHolder.getPipe().markForUpdate();
        routeHolder.update();
        PipeBehaviourDiamondItem routeBeh = (PipeBehaviourDiamondItem) routeHolder.getPipe().getBehaviour();
        ExpandedDiamondPipe routeExp = (ExpandedDiamondPipe) routeBeh;
        routeExp.chonkRecipes$expand();
        routeExp.chonkRecipes$setFilter(Direction.EAST.ordinal(), 12, new ItemStack(Items.EMERALD));
        routeExp.chonkRecipes$setFilter(Direction.WEST.ordinal(), 0, new ItemStack(Items.COAL));

        PipeEventItem.SideCheck emCheck = new PipeEventItem.SideCheck(routeHolder, (IFlowItems) routeHolder.getPipe().getFlow(), null, Direction.NORTH, new ItemStack(Items.EMERALD));
        routeBeh.sideCheck(emCheck);
        check(emCheck.isAllowed(Direction.EAST) && !emCheck.isAllowed(Direction.WEST) && emCheck.getOrder().get(0).contains(Direction.EAST),
            "routing_matches_extra_slot_12", "order=" + emCheck.getOrder() + " westAllowed=" + emCheck.isAllowed(Direction.WEST));

        PipeEventItem.SideCheck coalCheck = new PipeEventItem.SideCheck(routeHolder, (IFlowItems) routeHolder.getPipe().getFlow(), null, Direction.NORTH, new ItemStack(Items.COAL));
        routeBeh.sideCheck(coalCheck);
        check(coalCheck.isAllowed(Direction.WEST) && !coalCheck.isAllowed(Direction.EAST),
            "routing_still_matches_base_slot_0", "westAllowed=" + coalCheck.isAllowed(Direction.WEST) + " eastAllowed=" + coalCheck.isAllowed(Direction.EAST));

        // Fluid Diamond Pipe expansion & slot 11 routing
        BlockPos fluidRoutePos = ORIGIN.offset(8, 0, 0);
        TilePipeHolder fluidPipeEast = placePipe(w, player, fluidRoutePos.east(), BCTransportPipes.stoneFluid);
        TilePipeHolder fluidPipeWest = placePipe(w, player, fluidRoutePos.west(), BCTransportPipes.stoneFluid);
        TilePipeHolder fluidHolder = placePipe(w, player, fluidRoutePos, BCTransportPipes.diamondFluid);
        fluidHolder.getPipe().markForUpdate();
        fluidPipeEast.getPipe().markForUpdate();
        fluidPipeWest.getPipe().markForUpdate();
        fluidHolder.update();
        PipeBehaviourDiamondFluid fluidBeh = (PipeBehaviourDiamondFluid) fluidHolder.getPipe().getBehaviour();
        ExpandedDiamondPipe fluidExp = (ExpandedDiamondPipe) fluidBeh;
        ItemStack fluidExpItem = new ItemStack(expanderItem, 1);
        fluidExpItem.onItemUseFirst(clickPipe(w, player, fluidRoutePos, fluidExpItem, true));
        check(fluidExp.chonkRecipes$isExpanded() && fluidExpItem.isEmpty(), "fluid_diamond_pipe_expands", "expanded=" + fluidExp.chonkRecipes$isExpanded());
        fluidExp.chonkRecipes$setFilter(Direction.EAST.ordinal(), 11, new ItemStack(Items.WATER_BUCKET));
        fluidExp.chonkRecipes$setFilter(Direction.WEST.ordinal(), 0, new ItemStack(Items.LAVA_BUCKET));
        PipeEventFluid.SideCheck waterCheck = new PipeEventFluid.SideCheck(fluidHolder, (IFlowFluid) fluidHolder.getPipe().getFlow(), new FluidStack(Fluids.WATER, 1000));
        fluidBeh.sideCheck(waterCheck);
        check(waterCheck.isAllowed(Direction.EAST) && !waterCheck.isAllowed(Direction.WEST) && waterCheck.getOrder().contains(Direction.EAST),
            "fluid_routing_matches_extra_slot_11", "order=" + waterCheck.getOrder() + " westAllowed=" + waterCheck.isAllowed(Direction.WEST));

        // NBT save/reload roundtrip
        CompoundTag savedTag = diaBeh.writeToNbt();
        PipeBehaviourDiamondItem reloaded = new PipeBehaviourDiamondItem(diaHolder.getPipe(), savedTag);
        ExpandedDiamondPipe reloadedExp = (ExpandedDiamondPipe) reloaded;
        check(reloadedExp.chonkRecipes$isExpanded()
                && reloadedExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12).is(Items.EMERALD)
                && reloadedExp.chonkRecipes$getFilter(Direction.DOWN.ordinal(), 0).is(Items.STONE),
            "expander_nbt_roundtrip", "expanded=" + reloadedExp.chonkRecipes$isExpanded() + " slot12=" + reloadedExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12));

        // Network payload sync roundtrip
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        diaBeh.writePayload(buf, BCNetworkSide.SERVER);
        PipeBehaviourDiamondItem clientBeh = new PipeBehaviourDiamondItem(diaHolder.getPipe());
        clientBeh.readPayload(buf, BCNetworkSide.CLIENT, null);
        check(((ExpandedDiamondPipe) clientBeh).chonkRecipes$isExpanded(), "expander_payload_sync_roundtrip", "clientExpanded=" + ((ExpandedDiamondPipe) clientBeh).chonkRecipes$isExpanded());

        // Rotate rotates extra filters (EAST slot 12 emerald -> SOUTH slot 12 emerald)
        PipeBehaviourDiamondItem rotBeh = new PipeBehaviourDiamondItem(diaHolder.getPipe(), savedTag);
        rotBeh.rotate(Rotation.CLOCKWISE_90);
        check(((ExpandedDiamondPipe) rotBeh).chonkRecipes$getFilter(Direction.SOUTH.ordinal(), 12).is(Items.EMERALD)
                && ((ExpandedDiamondPipe) rotBeh).chonkRecipes$getFilter(Direction.EAST.ordinal(), 12).isEmpty(),
            "expander_rotate_moves_extra_filters", "south12=" + ((ExpandedDiamondPipe) rotBeh).chonkRecipes$getFilter(Direction.SOUTH.ordinal(), 12));

        // Drops include Filter Expander when expanded, not when unexpanded
        NonNullList<ItemStack> expandedDrops = NonNullList.create();
        diaBeh.addDrops(expandedDrops, 0);
        check(expandedDrops.stream().anyMatch(s -> s.is(expanderItem)), "expanded_pipe_drops_expander", "drops=" + expandedDrops);
        NonNullList<ItemStack> normalDrops = NonNullList.create();
        new PipeBehaviourDiamondItem(diaHolder.getPipe()).addDrops(normalDrops, 0);
        check(normalDrops.stream().noneMatch(s -> s.is(expanderItem)), "unexpanded_pipe_does_not_drop_expander", "drops=" + normalDrops);

        // 3. Filter Copier tests
        ItemStack copier = new ItemStack(copierItem);

        // 3a. Normal 9-slot Diamond -> Normal 9-slot Diamond
        BlockPos d9SrcPos = ORIGIN.offset(0, 0, 6);
        BlockPos d9DstPos = ORIGIN.offset(2, 0, 6);
        TilePipeHolder d9Src = placePipe(w, player, d9SrcPos, BCTransportPipes.diamondItem);
        TilePipeHolder d9Dst = placePipe(w, player, d9DstPos, BCTransportPipes.diamondItem);
        ((PipeBehaviourDiamondItem) d9Src.getPipe().getBehaviour()).filters.setStackInSlot(Direction.NORTH.ordinal() * 9 + 3, new ItemStack(Items.GOLD_INGOT));
        copier.onItemUseFirst(clickPipe(w, player, d9SrcPos, copier, true));
        SavedPipeFilters saved9 = copier.get(PipeUtilities.SAVED_PIPE_FILTERS.get());
        check(saved9 != null && saved9.nonEmptyCount() == 1 && saved9.slotsPerSide() == 9, "copier_copies_normal_diamond", "saved=" + saved9);
        copier.onItemUseFirst(clickPipe(w, player, d9DstPos, copier, false));
        check(((PipeBehaviourDiamondItem) d9Dst.getPipe().getBehaviour()).filters.getStackInSlot(Direction.NORTH.ordinal() * 9 + 3).is(Items.GOLD_INGOT),
            "copier_pastes_normal_diamond", "dst=" + ((PipeBehaviourDiamondItem) d9Dst.getPipe().getBehaviour()).filters.getStackInSlot(Direction.NORTH.ordinal() * 9 + 3));

        // 3b. Expanded 13-slot Diamond -> Expanded 13-slot Diamond
        BlockPos d13DstPos = ORIGIN.offset(4, 0, 6);
        TilePipeHolder d13Dst = placePipe(w, player, d13DstPos, BCTransportPipes.diamondItem);
        ((ExpandedDiamondPipe) d13Dst.getPipe().getBehaviour()).chonkRecipes$expand();
        copier.onItemUseFirst(clickPipe(w, player, diaPos, copier, true));
        SavedPipeFilters saved13 = copier.get(PipeUtilities.SAVED_PIPE_FILTERS.get());
        check(saved13 != null && saved13.slotsPerSide() == 13 && saved13.nonEmptyCount() == 55, "copier_copies_expanded_diamond", "count=" + (saved13 == null ? -1 : saved13.nonEmptyCount()));
        copier.onItemUseFirst(clickPipe(w, player, d13DstPos, copier, false));
        ExpandedDiamondPipe d13DstExp = (ExpandedDiamondPipe) d13Dst.getPipe().getBehaviour();
        check(d13DstExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12).is(Items.EMERALD)
                && d13DstExp.chonkRecipes$getFilter(Direction.DOWN.ordinal(), 0).is(Items.STONE),
            "copier_pastes_expanded_diamond", "slot12=" + d13DstExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12));

        // 3b2. Pasting 9-slot Diamond onto 13-slot expanded Diamond clears stale extra slots 9..12
        FilterCopierItem.applyFilters(d13Dst.getPipe(), SavedPipeFilters.PipeFilterType.DIAMOND_ITEM, saved9);
        check(d13DstExp.chonkRecipes$getFilter(Direction.NORTH.ordinal(), 3).is(Items.GOLD_INGOT)
                && d13DstExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12).isEmpty(),
            "copier_9_to_13_clears_stale_extra_slots", "north3=" + d13DstExp.chonkRecipes$getFilter(Direction.NORTH.ordinal(), 3) + " east12=" + d13DstExp.chonkRecipes$getFilter(Direction.EAST.ordinal(), 12));

        // 3c. Expanded 13-slot Diamond -> Unexpanded 9-slot Diamond (truncation)
        FilterCopierItem.PasteResult trunc = FilterCopierItem.applyFilters(d9Dst.getPipe(), SavedPipeFilters.PipeFilterType.DIAMOND_ITEM, saved13);
        check(trunc.pasted() == 54 && trunc.dropped() == 1, "copier_13_to_9_truncates_and_counts_dropped",
            "pasted=" + trunc.pasted() + " dropped=" + trunc.dropped());
        check(((ExpandedDiamondPipe) d9Dst.getPipe().getBehaviour()).chonkRecipes$getFilter(Direction.DOWN.ordinal(), 0).is(Items.STONE),
            "copier_13_to_9_still_pastes_0_to_8", "slot0=" + ((ExpandedDiamondPipe) d9Dst.getPipe().getBehaviour()).chonkRecipes$getFilter(Direction.DOWN.ordinal(), 0));

        // 3d. Incompatible target rejection (Diamond Item saved -> Diamond Fluid target)
        BlockPos dfTargetPos = ORIGIN.offset(6, 0, 6);
        TilePipeHolder dfTarget = placePipe(w, player, dfTargetPos, BCTransportPipes.diamondFluid);
        ((PipeBehaviourDiamondFluid) dfTarget.getPipe().getBehaviour()).filters.setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
        copier.onItemUseFirst(clickPipe(w, player, dfTargetPos, copier, false));
        check(((PipeBehaviourDiamondFluid) dfTarget.getPipe().getBehaviour()).filters.getStackInSlot(0).is(Items.WATER_BUCKET),
            "copier_rejects_item_to_fluid_diamond", "preserved=" + ((PipeBehaviourDiamondFluid) dfTarget.getPipe().getBehaviour()).filters.getStackInSlot(0));

        // 3e. Engineered Diamond Extraction Pipe (Item & Fluid) + incompatible rejection
        BlockPos edItemSrcPos = ORIGIN.offset(0, 0, 12);
        BlockPos edItemDstPos = ORIGIN.offset(2, 0, 12);
        BlockPos edFluidSrcPos = ORIGIN.offset(4, 0, 12);
        BlockPos edFluidDstPos = ORIGIN.offset(6, 0, 12);
        TilePipeHolder edItemSrc = placePipe(w, player, edItemSrcPos, EngineeredPipes.DEFINITION_DIAMOND_ITEM);
        TilePipeHolder edItemDst = placePipe(w, player, edItemDstPos, EngineeredPipes.DEFINITION_DIAMOND_ITEM);
        TilePipeHolder edFluidSrc = placePipe(w, player, edFluidSrcPos, EngineeredPipes.DEFINITION_DIAMOND_FLUID);
        TilePipeHolder edFluidDst = placePipe(w, player, edFluidDstPos, EngineeredPipes.DEFINITION_DIAMOND_FLUID);

        PipeBehaviourEngineeredDiamondWood edISrcBeh = (PipeBehaviourEngineeredDiamondWood) edItemSrc.getPipe().getBehaviour();
        edISrcBeh.filters.setStackInSlot(0, new ItemStack(Items.DIAMOND));
        edISrcBeh.filters.setStackInSlot(17, new ItemStack(Items.NETHERITE_INGOT));
        edISrcBeh.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.BLACK_LIST;

        copier.onItemUseFirst(clickPipe(w, player, edItemSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, edItemDstPos, copier, false));
        PipeBehaviourEngineeredDiamondWood edIDstBeh = (PipeBehaviourEngineeredDiamondWood) edItemDst.getPipe().getBehaviour();
        check(edIDstBeh.filters.getStackInSlot(0).is(Items.DIAMOND)
                && edIDstBeh.filters.getStackInSlot(17).is(Items.NETHERITE_INGOT)
                && edIDstBeh.filterMode == PipeBehaviourEngineeredDiamondWood.FilterMode.BLACK_LIST,
            "copier_engineered_diamond_item_copy_paste", "mode=" + edIDstBeh.filterMode + " slot17=" + edIDstBeh.filters.getStackInSlot(17));

        // Reject pasting Engineered Item onto Engineered Fluid
        PipeBehaviourEngineeredDiamondWood edFSrcBeh = (PipeBehaviourEngineeredDiamondWood) edFluidSrc.getPipe().getBehaviour();
        edFSrcBeh.filters.setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        edFSrcBeh.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN;
        copier.onItemUseFirst(clickPipe(w, player, edFluidSrcPos, copier, false));
        check(edFSrcBeh.filters.getStackInSlot(0).is(Items.LAVA_BUCKET) && edFSrcBeh.filterMode == PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN,
            "copier_rejects_eng_item_to_eng_fluid", "preserved=" + edFSrcBeh.filters.getStackInSlot(0));

        // Copy Engineered Fluid -> Engineered Fluid
        copier.onItemUseFirst(clickPipe(w, player, edFluidSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, edFluidDstPos, copier, false));
        PipeBehaviourEngineeredDiamondWood edFDstBeh = (PipeBehaviourEngineeredDiamondWood) edFluidDst.getPipe().getBehaviour();
        check(edFDstBeh.filters.getStackInSlot(0).is(Items.LAVA_BUCKET) && edFDstBeh.filterMode == PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN,
            "copier_engineered_diamond_fluid_copy_paste", "mode=" + edFDstBeh.filterMode);

        // 3f. BuildCraft Diamond Wooden Pipe & Emzuli Pipe
        BlockPos wdSrcPos = ORIGIN.offset(8, 0, 12);
        BlockPos wdDstPos = ORIGIN.offset(10, 0, 12);
        TilePipeHolder wdSrc = placePipe(w, player, wdSrcPos, BCTransportPipes.diaWoodItem);
        TilePipeHolder wdDst = placePipe(w, player, wdDstPos, BCTransportPipes.diaWoodItem);
        PipeBehaviourWoodDiamond wdSrcBeh = (PipeBehaviourWoodDiamond) wdSrc.getPipe().getBehaviour();
        wdSrcBeh.filters.setStackInSlot(2, new ItemStack(Items.IRON_INGOT));
        wdSrcBeh.filterMode = PipeBehaviourWoodDiamond.FilterMode.BLACK_LIST;
        copier.onItemUseFirst(clickPipe(w, player, wdSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, wdDstPos, copier, false));
        PipeBehaviourWoodDiamond wdDstBeh = (PipeBehaviourWoodDiamond) wdDst.getPipe().getBehaviour();
        check(wdDstBeh.filters.getStackInSlot(2).is(Items.IRON_INGOT) && wdDstBeh.filterMode == PipeBehaviourWoodDiamond.FilterMode.BLACK_LIST,
            "copier_bc_wood_diamond_copy_paste", "mode=" + wdDstBeh.filterMode);

        // 3g. Cross-paste: BuildCraft Diamond Wooden Extraction <-> Engineered Diamond Wooden (item & fluid)
        BlockPos wdFluidSrcPos = ORIGIN.offset(0, 0, 18);
        BlockPos wdFluidDstPos = ORIGIN.offset(2, 0, 18);
        TilePipeHolder wdFluidSrc = placePipe(w, player, wdFluidSrcPos, BCTransportPipes.diaWoodFluid);
        TilePipeHolder wdFluidDst = placePipe(w, player, wdFluidDstPos, BCTransportPipes.diaWoodFluid);
        PipeBehaviourWoodDiamond wdFSrcBeh = (PipeBehaviourWoodDiamond) wdFluidSrc.getPipe().getBehaviour();
        PipeBehaviourWoodDiamond wdFDstBeh = (PipeBehaviourWoodDiamond) wdFluidDst.getPipe().getBehaviour();

        // BC item -> Engineered item: filters and mode carried over, Engineered slots 9..17 cleared
        edIDstBeh.filters.setStackInSlot(12, new ItemStack(Items.COAL));
        copier.onItemUseFirst(clickPipe(w, player, wdSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, edItemDstPos, copier, false));
        check(edIDstBeh.filters.getStackInSlot(2).is(Items.IRON_INGOT) && edIDstBeh.filters.getStackInSlot(12).isEmpty()
                && edIDstBeh.filterMode == PipeBehaviourEngineeredDiamondWood.FilterMode.BLACK_LIST,
            "copier_bc_wood_diamond_item_to_engineered_item", "slot2=" + edIDstBeh.filters.getStackInSlot(2) + " slot12=" + edIDstBeh.filters.getStackInSlot(12) + " mode=" + edIDstBeh.filterMode);

        // Engineered item -> BC item with <= 9 filters spread over 18 slots: compacted in order
        for (int i = 0; i < 18; i++) {
            edISrcBeh.filters.setStackInSlot(i, ItemStack.EMPTY);
        }
        edISrcBeh.filters.setStackInSlot(1, new ItemStack(Items.DIAMOND));
        edISrcBeh.filters.setStackInSlot(10, new ItemStack(Items.EMERALD));
        edISrcBeh.filters.setStackInSlot(15, new ItemStack(Items.REDSTONE));
        edISrcBeh.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.ROUND_ROBIN;
        copier.onItemUseFirst(clickPipe(w, player, edItemSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, wdDstPos, copier, false));
        check(wdDstBeh.filters.getStackInSlot(0).is(Items.DIAMOND) && wdDstBeh.filters.getStackInSlot(1).is(Items.EMERALD)
                && wdDstBeh.filters.getStackInSlot(2).is(Items.REDSTONE) && wdDstBeh.filters.getStackInSlot(3).isEmpty()
                && wdDstBeh.filterMode == PipeBehaviourWoodDiamond.FilterMode.ROUND_ROBIN,
            "copier_engineered_item_to_bc_compacts_when_fits",
            "slots=" + wdDstBeh.filters.getStackInSlot(0) + "," + wdDstBeh.filters.getStackInSlot(1) + "," + wdDstBeh.filters.getStackInSlot(2) + "," + wdDstBeh.filters.getStackInSlot(3) + " mode=" + wdDstBeh.filterMode);

        // Engineered item -> BC item with 10 filters: refused, target untouched
        for (int i = 0; i < 18; i++) {
            edISrcBeh.filters.setStackInSlot(i, i < 5 || i >= 13 ? new ItemStack(Items.STONE) : ItemStack.EMPTY);
        }
        edISrcBeh.filterMode = PipeBehaviourEngineeredDiamondWood.FilterMode.BLACK_LIST;
        copier.onItemUseFirst(clickPipe(w, player, edItemSrcPos, copier, true));
        SavedPipeFilters savedEd = copier.get(PipeUtilities.SAVED_PIPE_FILTERS.get());
        copier.onItemUseFirst(clickPipe(w, player, wdDstPos, copier, false));
        check(savedEd != null && savedEd.nonEmptyCount() == 10
                && wdDstBeh.filters.getStackInSlot(0).is(Items.DIAMOND) && wdDstBeh.filters.getStackInSlot(1).is(Items.EMERALD)
                && wdDstBeh.filters.getStackInSlot(2).is(Items.REDSTONE) && wdDstBeh.filterMode == PipeBehaviourWoodDiamond.FilterMode.ROUND_ROBIN
                && copier.get(PipeUtilities.SAVED_PIPE_FILTERS.get()) == savedEd,
            "copier_engineered_item_to_bc_refuses_when_too_many", "savedCount=" + (savedEd == null ? -1 : savedEd.nonEmptyCount()) + " slot0=" + wdDstBeh.filters.getStackInSlot(0) + " mode=" + wdDstBeh.filterMode);

        // Item/fluid mismatch across the two pipe families stays refused
        copier.onItemUseFirst(clickPipe(w, player, wdFluidDstPos, copier, false));
        check(wdFDstBeh.filters.getStackInSlot(0).isEmpty(), "copier_rejects_engineered_item_to_bc_fluid", "slot0=" + wdFDstBeh.filters.getStackInSlot(0));

        // Fluid: BC fluid -> Engineered fluid
        wdFSrcBeh.filters.setStackInSlot(3, new ItemStack(Items.WATER_BUCKET));
        wdFSrcBeh.filters.setStackInSlot(8, new ItemStack(Items.LAVA_BUCKET));
        wdFSrcBeh.filterMode = PipeBehaviourWoodDiamond.FilterMode.BLACK_LIST;
        copier.onItemUseFirst(clickPipe(w, player, wdFluidSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, edFluidDstPos, copier, false));
        check(edFDstBeh.filters.getStackInSlot(3).is(Items.WATER_BUCKET) && edFDstBeh.filters.getStackInSlot(8).is(Items.LAVA_BUCKET)
                && edFDstBeh.filters.getStackInSlot(0).isEmpty() && edFDstBeh.filterMode == PipeBehaviourEngineeredDiamondWood.FilterMode.BLACK_LIST,
            "copier_bc_wood_diamond_fluid_to_engineered_fluid", "slot3=" + edFDstBeh.filters.getStackInSlot(3) + " mode=" + edFDstBeh.filterMode);

        // Fluid: Engineered fluid -> BC fluid
        copier.onItemUseFirst(clickPipe(w, player, edFluidDstPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, wdFluidDstPos, copier, false));
        // Engineered has 18 slots, so its filters (slots 3 and 8) are compacted into BC slots 0 and 1
        check(wdFDstBeh.filters.getStackInSlot(0).is(Items.WATER_BUCKET) && wdFDstBeh.filters.getStackInSlot(1).is(Items.LAVA_BUCKET)
                && wdFDstBeh.filters.getStackInSlot(2).isEmpty() && wdFDstBeh.filterMode == PipeBehaviourWoodDiamond.FilterMode.BLACK_LIST,
            "copier_engineered_fluid_to_bc_wood_diamond_fluid", "slot0=" + wdFDstBeh.filters.getStackInSlot(0) + " mode=" + wdFDstBeh.filterMode);
        copier.onItemUseFirst(clickPipe(w, player, wdDstPos, copier, false));
        check(wdDstBeh.filters.getStackInSlot(0).is(Items.DIAMOND) && wdDstBeh.filters.getStackInSlot(2).is(Items.REDSTONE)
                && wdDstBeh.filterMode == PipeBehaviourWoodDiamond.FilterMode.ROUND_ROBIN,
            "copier_rejects_engineered_fluid_to_bc_item", "slot0=" + wdDstBeh.filters.getStackInSlot(0) + " mode=" + wdDstBeh.filterMode);

        BlockPos emSrcPos = ORIGIN.offset(12, 0, 12);
        BlockPos emDstPos = ORIGIN.offset(14, 0, 12);
        TilePipeHolder emSrc = placePipe(w, player, emSrcPos, BCTransportPipes.emzuliItem);
        TilePipeHolder emDst = placePipe(w, player, emDstPos, BCTransportPipes.emzuliItem);
        PipeBehaviourEmzuli emSrcBeh = (PipeBehaviourEmzuli) emSrc.getPipe().getBehaviour();
        emSrcBeh.invFilters.setStackInSlot(0, new ItemStack(Items.REDSTONE));
        emSrcBeh.slotColours.put(PipeBehaviourEmzuli.SlotIndex.SQUARE, DyeColor.CYAN);
        copier.onItemUseFirst(clickPipe(w, player, emSrcPos, copier, true));
        copier.onItemUseFirst(clickPipe(w, player, emDstPos, copier, false));
        PipeBehaviourEmzuli emDstBeh = (PipeBehaviourEmzuli) emDst.getPipe().getBehaviour();
        check(emDstBeh.invFilters.getStackInSlot(0).is(Items.REDSTONE)
                && emDstBeh.slotColours.get(PipeBehaviourEmzuli.SlotIndex.SQUARE) == DyeColor.CYAN,
            "copier_emzuli_copy_paste", "colour=" + emDstBeh.slotColours.get(PipeBehaviourEmzuli.SlotIndex.SQUARE));

        // 3g. Shift+Right-click in air clears saved filters
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, copier);
        InteractionResult clearRes = copier.getItem().use(w, player, InteractionHand.MAIN_HAND);
        check(clearRes.consumesAction() && !copier.has(PipeUtilities.SAVED_PIPE_FILTERS.get()),
            "copier_shift_air_clears_saved_filters", "res=" + clearRes + " has=" + copier.has(PipeUtilities.SAVED_PIPE_FILTERS.get()));
    }
}
