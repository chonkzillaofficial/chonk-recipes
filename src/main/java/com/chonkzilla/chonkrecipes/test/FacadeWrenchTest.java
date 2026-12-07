package com.chonkzilla.chonkrecipes.test;

import java.util.UUID;

import com.chonkzilla.chonkrecipes.item.ChonkWrenchItem;
import com.chonkzilla.chonkrecipes.item.ElectricChonkWrenchItem;
import com.mojang.authlib.GameProfile;

import buildcraft.silicon.BCSiliconItems;
import buildcraft.silicon.item.ItemPluggableFacade;
import buildcraft.silicon.plug.FacadeInstance;
import buildcraft.silicon.plug.FacadeStateManager;
import buildcraft.silicon.plug.PluggableFacade;
import buildcraft.transport.BCTransportBlocks;
import buildcraft.transport.BCTransportItems;
import buildcraft.transport.internal.pluggable.PipePluggable;
import buildcraft.transport.tile.TilePipeHolder;

import me.kenny.ic2r.api.item.ElectricItem;
import me.kenny.ic2r.core.item.ElectricItemManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Dedicated-server harness for shift-right-click BuildCraft facade removal.
 * Enabled only when {@code -Dchonk.test=facade}. Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class FacadeWrenchTest {
    static final BlockPos ORIGIN = new BlockPos(40, 80, 40);
    static int failures = 0;

    static void log(String s) {
        System.out.println("CHONKTEST FACADE " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            log("PASS " + label + " " + detail);
        } else {
            failures++;
            log("FAIL " + label + " " + detail);
        }
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(Identifier.parse(id)).get().value();
    }

    static FakePlayer player(ServerLevel w, ItemStack held) {
        FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000023"), "chonk_facade_test"));
        fp.snapTo(ORIGIN.getX() + 0.5, ORIGIN.getY(), ORIGIN.getZ() + 0.5);
        fp.getAbilities().instabuild = false;
        fp.setShiftKeyDown(false);
        fp.setItemInHand(InteractionHand.MAIN_HAND, held);
        // Clear leftover inventory so facade-return checks are clean.
        for (int i = 0; i < fp.getInventory().getContainerSize(); i++) {
            ItemStack s = fp.getInventory().getItem(i);
            if (s != held) {
                fp.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        fp.setItemInHand(InteractionHand.MAIN_HAND, held);
        return fp;
    }

    static UseOnContext ctx(FakePlayer player, BlockPos pos, Direction face, boolean sneak) {
        player.setShiftKeyDown(sneak);
        Vec3 hit = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).relative(face, 0.51);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    static InteractionResult use(ItemStack stack, UseOnContext context) {
        return ((ChonkWrenchItem) stack.getItem()).tryWrenchUse(context);
    }

    static int countFacadeItems(FakePlayer fp, Item facadeItem) {
        int n = 0;
        for (int i = 0; i < fp.getInventory().getContainerSize(); i++) {
            ItemStack s = fp.getInventory().getItem(i);
            if (s.is(facadeItem)) {
                n += s.getCount();
            }
        }
        return n;
    }

    static void discardDrops(ServerLevel w, BlockPos pos) {
        for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0))) {
            e.discard();
        }
    }

    static TilePipeHolder placePiped(ServerLevel w, BlockPos pos, FakePlayer placer) {
        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        w.setBlock(pos, BCTransportBlocks.pipeHolder.get().defaultBlockState(), 3);
        if (!(w.getBlockEntity(pos) instanceof TilePipeHolder tile)) {
            return null;
        }
        ItemStack pipe = new ItemStack(BCTransportItems.PIPE_ITEM_COBBLE.get());
        tile.onPlacedBy(placer, pipe);
        return tile;
    }

    static boolean attachStoneFacade(TilePipeHolder tile, Direction face, FakePlayer placer) {
        var info = FacadeStateManager.getInfoForBlock(Blocks.STONE);
        if (info == null) {
            log("INFO no FacadeStateManager entry for stone");
            return false;
        }
        ItemPluggableFacade facadeItem = (ItemPluggableFacade) BCSiliconItems.PLUG_FACADE_ITEM.get();
        ItemStack stack = facadeItem.createItemStack(FacadeInstance.createSingle(info, false));
        PipePluggable plug = facadeItem.onPlace(stack, tile, face, placer, InteractionHand.MAIN_HAND);
        if (plug == PipePluggable.EMPTY) {
            return false;
        }
        tile.replacePluggable(face, plug);
        return tile.getPluggable(face) instanceof PluggableFacade;
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"facade".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        failures = 0;
        try {
            run(w);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        }
        log(failures == 0 ? "ALL PASSED" : "FAILURES=" + failures);
        srv.halt(false);
    }

    static void run(ServerLevel w) {
        w.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SIMULATION, new ChunkPos(ORIGIN.getX() >> 4, ORIGIN.getZ() >> 4), 4);
        w.getChunkAt(ORIGIN);
        check(ModList.get().isLoaded("buildcrafttransport") && ModList.get().isLoaded("buildcraftsilicon"),
            "bc_silicon_loaded", "transport=" + ModList.get().isLoaded("buildcrafttransport")
                + " silicon=" + ModList.get().isLoaded("buildcraftsilicon"));

        Item chonkItem = item("chonk_recipes:chonk_wrench");
        Item electricItem = item("chonk_recipes:electric_chonk_wrench");
        Item facadeItem = BCSiliconItems.PLUG_FACADE_ITEM.get();
        check(chonkItem instanceof ChonkWrenchItem && electricItem instanceof ElectricChonkWrenchItem, "wrench_items", "");

        ItemStack setupTool = new ItemStack(chonkItem);
        FakePlayer placer = player(w, setupTool);

        // --- mechanical wrench removes the facade on the clicked face
        BlockPos pos = ORIGIN;
        TilePipeHolder tile = placePiped(w, pos, placer);
        check(tile != null && tile.getPipe() != null, "pipe_placed", tile == null ? "no tile" : String.valueOf(tile.getPipe()));
        check(attachStoneFacade(tile, Direction.NORTH, placer), "facade_attached_north",
            "plug=" + (tile == null ? "null" : tile.getPluggable(Direction.NORTH).getClass().getSimpleName()));
        check(attachStoneFacade(tile, Direction.SOUTH, placer), "facade_attached_south", "");

        ItemStack wrench = new ItemStack(chonkItem);
        FakePlayer fp = player(w, wrench);
        discardDrops(w, pos);

        // Non-shift right-click must not remove a facade.
        InteractionResult noSneak = use(wrench, ctx(fp, pos, Direction.NORTH, false));
        check(tile.getPluggable(Direction.NORTH) instanceof PluggableFacade,
            "no_sneak_leaves_facade", "result=" + noSneak + " north=" + tile.getPluggable(Direction.NORTH).getClass().getSimpleName());
        check(wrench.getDamageValue() == 0, "no_sneak_no_durability", "dmg=" + wrench.getDamageValue());

        // Click a face without a facade (EAST): do not touch NORTH/SOUTH, do not consume durability.
        InteractionResult miss = use(wrench, ctx(fp, pos, Direction.EAST, true));
        check(miss == InteractionResult.PASS
                && tile.getPluggable(Direction.NORTH) instanceof PluggableFacade
                && tile.getPluggable(Direction.SOUTH) instanceof PluggableFacade
                && wrench.getDamageValue() == 0,
            "sneak_empty_face_passes",
            "result=" + miss + " dmg=" + wrench.getDamageValue());

        // Shift-right-click NORTH: remove only that facade, give it back, spend 1 durability, pipe remains.
        InteractionResult removed = use(wrench, ctx(fp, pos, Direction.NORTH, true));
        boolean northGone = tile.getPluggable(Direction.NORTH) == PipePluggable.EMPTY;
        boolean southKept = tile.getPluggable(Direction.SOUTH) instanceof PluggableFacade;
        boolean pipeLeft = w.getBlockState(pos).getBlock() == BCTransportBlocks.pipeHolder.get()
            && tile.getPipe() != null;
        int got = countFacadeItems(fp, facadeItem);
        check(removed == InteractionResult.SUCCESS && northGone && southKept && pipeLeft,
            "sneak_removes_clicked_facade",
            "result=" + removed + " northGone=" + northGone + " southKept=" + southKept + " pipeLeft=" + pipeLeft);
        check(wrench.getDamageValue() == 1, "mechanical_costs_1_durability", "dmg=" + wrench.getDamageValue());
        check(got >= 1, "facade_returned_to_player", "count=" + got);

        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);

        // --- electric wrench: 100 EU, facade returned, uncharged wrench refuses
        BlockPos epos = ORIGIN.east(2);
        TilePipeHolder etile = placePiped(w, epos, placer);
        check(attachStoneFacade(etile, Direction.UP, placer), "electric_facade_attached", "");
        ItemStack emptyE = new ItemStack(electricItem);
        FakePlayer efp = player(w, emptyE);
        efp.snapTo(epos.getX() + 0.5, epos.getY(), epos.getZ() + 0.5);
        double emptyCharge = ElectricItem.manager.getCharge(emptyE);
        InteractionResult noEu = use(emptyE, ctx(efp, epos, Direction.UP, true));
        check(noEu == InteractionResult.PASS && etile.getPluggable(Direction.UP) instanceof PluggableFacade,
            "uncharged_electric_refuses", "result=" + noEu + " charge=" + emptyCharge);

        ItemStack charged = ElectricItemManager.getCharged(electricItem, Double.POSITIVE_INFINITY);
        efp.setItemInHand(InteractionHand.MAIN_HAND, charged);
        // clear any leftover facade items from the previous player instance (same GameProfile fake player)
        for (int i = 0; i < efp.getInventory().getContainerSize(); i++) {
            ItemStack s = efp.getInventory().getItem(i);
            if (s.is(facadeItem)) {
                efp.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        double before = ElectricItem.manager.getCharge(charged);
        InteractionResult eRemoved = use(charged, ctx(efp, epos, Direction.UP, true));
        double after = ElectricItem.manager.getCharge(charged);
        boolean eGone = etile.getPluggable(Direction.UP) == PipePluggable.EMPTY;
        int eGot = countFacadeItems(efp, facadeItem);
        check(eRemoved == InteractionResult.SUCCESS && eGone, "electric_removes_facade", "result=" + eRemoved + " gone=" + eGone);
        check(before == 12000.0 && after == 11900.0, "electric_costs_100_eu", before + " -> " + after);
        check(eGot >= 1, "electric_facade_returned", "count=" + eGot);
        w.setBlock(epos, Blocks.AIR.defaultBlockState(), 3);

        // --- double-chest guard still wins even when sneaking with the wrench
        BlockPos left = ORIGIN.south(3);
        BlockPos right = left.east();
        var lb = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        var rb = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT);
        w.setBlock(left, lb, 3);
        w.setBlock(right, rb, 3);
        ItemStack chestWrench = new ItemStack(chonkItem);
        FakePlayer cfp = player(w, chestWrench);
        cfp.snapTo(left.getX() + 0.5, left.getY(), left.getZ() + 0.5);
        InteractionResult chest = use(chestWrench, ctx(cfp, left, Direction.UP, true));
        check(chest == InteractionResult.PASS && w.getBlockState(left).equals(lb) && w.getBlockState(right).equals(rb),
            "sneak_double_chest_still_refused", "result=" + chest);
        w.setBlock(left, Blocks.AIR.defaultBlockState(), 3);
        w.setBlock(right, Blocks.AIR.defaultBlockState(), 3);
    }
}
