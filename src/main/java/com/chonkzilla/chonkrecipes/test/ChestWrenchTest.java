package com.chonkzilla.chonkrecipes.test;

import java.util.UUID;

import com.chonkzilla.chonkrecipes.item.ChonkWrenchItem;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Dedicated-server harness for the double-chest rotation guard.
 * Enabled only when {@code -Dchonk.test=chest}. Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class ChestWrenchTest {
    static final BlockPos ORIGIN = new BlockPos(40, 80, 40);
    static int failures = 0;

    static void log(String s) {
        System.out.println("CHONKTEST CHEST " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            log("PASS " + label + " " + detail);
        } else {
            failures++;
            log("FAIL " + label + " " + detail);
        }
    }

    static boolean enabled() {
        return "chest".equals(System.getProperty("chonk.test"));
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(Identifier.parse(id)).get().value();
    }

    static FakePlayer player(ServerLevel w, ItemStack held) {
        FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000021"), "chonk_chest_wrench_test"));
        fp.setItemInHand(InteractionHand.MAIN_HAND, held);
        return fp;
    }

    static UseOnContext ctx(FakePlayer player, BlockPos pos, Direction face) {
        Vec3 hit = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    static InteractionResult useWrench(ItemStack stack, UseOnContext context) {
        return ((ChonkWrenchItem) stack.getItem()).tryWrenchUse(context);
    }

    static BlockState chest(Direction facing, ChestType type) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing).setValue(ChestBlock.TYPE, type);
    }

    static BlockState trapped(Direction facing, ChestType type) {
        return Blocks.TRAPPED_CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing).setValue(ChestBlock.TYPE, type);
    }

    static void place(ServerLevel w, BlockPos pos, BlockState state) {
        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        w.setBlock(pos, state, 3);
        w.getBlockEntity(pos);
    }

    static String describe(BlockState state) {
        if (!state.hasProperty(ChestBlock.TYPE)) {
            return String.valueOf(state);
        }
        return BuiltInRegistries.BLOCK.getKey(state.getBlock())
            + " facing=" + state.getValue(ChestBlock.FACING)
            + " type=" + state.getValue(ChestBlock.TYPE);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!enabled()) {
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

        Item chonkItem = item("chonk_recipes:chonk_wrench");
        Item electricItem = item("chonk_recipes:electric_chonk_wrench");
        check(chonkItem instanceof ChonkWrenchItem, "chonk_item", chonkItem.getClass().getName());
        check(electricItem instanceof ChonkWrenchItem, "electric_item", electricItem.getClass().getName());

        testSingleRotates(w, new ItemStack(chonkItem), "chonk");
        testSingleRotates(w, new ItemStack(electricItem), "electric");
        testDoubleRefused(w, new ItemStack(chonkItem), Blocks.CHEST, "chonk_double");
        testDoubleRefused(w, new ItemStack(electricItem), Blocks.CHEST, "electric_double");
        testDoubleRefused(w, new ItemStack(chonkItem), Blocks.TRAPPED_CHEST, "chonk_trapped_double");
        testDoubleRefused(w, new ItemStack(electricItem), Blocks.TRAPPED_CHEST, "electric_trapped_double");
    }

    static void testSingleRotates(ServerLevel w, ItemStack wrench, String prefix) {
        BlockPos pos = ORIGIN.above(2);
        BlockState before = chest(Direction.NORTH, ChestType.SINGLE);
        place(w, pos, before);
        FakePlayer fp = player(w, wrench);
        InteractionResult result = useWrench(wrench, ctx(fp, pos, Direction.UP));
        BlockState after = w.getBlockState(pos);
        boolean rotated = after.getBlock() == Blocks.CHEST
            && after.getValue(ChestBlock.TYPE) == ChestType.SINGLE
            && after.getValue(ChestBlock.FACING) != Direction.NORTH;
        check(result == InteractionResult.SUCCESS && rotated,
            prefix + "_single_rotates",
            "result=" + result + " after=" + describe(after));
        w.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    static void testDoubleRefused(ServerLevel w, ItemStack wrench, net.minecraft.world.level.block.Block block, String prefix) {
        // FACING NORTH + TYPE LEFT means the partner is to the east.
        BlockPos left = ORIGIN;
        BlockPos right = ORIGIN.east();
        BlockState leftBefore = block.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockState rightBefore = block.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT);
        place(w, left, leftBefore);
        place(w, right, rightBefore);

        FakePlayer fp = player(w, wrench);
        InteractionResult leftResult = useWrench(wrench, ctx(fp, left, Direction.UP));
        BlockState leftAfter = w.getBlockState(left);
        BlockState rightAfter = w.getBlockState(right);
        boolean leftUnchanged = leftAfter.equals(leftBefore);
        boolean rightUnchanged = rightAfter.equals(rightBefore);
        check(leftResult == InteractionResult.PASS && leftUnchanged && rightUnchanged,
            prefix + "_left_refused",
            "result=" + leftResult + " left=" + describe(leftAfter) + " right=" + describe(rightAfter));

        InteractionResult rightResult = useWrench(wrench, ctx(fp, right, Direction.UP));
        leftAfter = w.getBlockState(left);
        rightAfter = w.getBlockState(right);
        check(rightResult == InteractionResult.PASS
                && leftAfter.equals(leftBefore)
                && rightAfter.equals(rightBefore),
            prefix + "_right_refused",
            "result=" + rightResult + " left=" + describe(leftAfter) + " right=" + describe(rightAfter));

        w.setBlock(left, Blocks.AIR.defaultBlockState(), 3);
        w.setBlock(right, Blocks.AIR.defaultBlockState(), 3);
    }
}
