package com.chonkzilla.chonkrecipes.test;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import me.kenny.ic2r.core.ContainerBase;
import me.kenny.ic2r.core.IHasGui;
import me.kenny.ic2r.core.slot.SlotArmor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Dedicated-server harness proving IC2R containers that use SlotArmor (electric storage block,
 * magnetizer) construct cleanly and that armor placement in those slots still works.
 * Enabled only when {@code -Dchonk.test=slotarmor}. Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class SlotArmorContainerTest {
    static final BlockPos ORIGIN = new BlockPos(40, 80, 40);
    static int failures = 0;

    static void log(String s) {
        System.out.println("CHONKTEST SLOTARMOR " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            log("PASS " + label + " " + detail);
        } else {
            failures++;
            log("FAIL " + label + " " + detail);
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"slotarmor".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        failures = 0;
        try {
            String ic2 = ModList.get().getModContainerById("ic2r").map(c -> c.getModInfo().getVersion().toString()).orElse("missing");
            log("INFO ic2r_version " + ic2);
            FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000031"), "chonk_slotarmor_test"));
            testBlock(w, fp, "ic2r:batbox", ORIGIN);
            testBlock(w, fp, "ic2r:magnetizer", ORIGIN.east(3));
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        }
        log(failures == 0 ? "ALL PASSED" : "FAILURES=" + failures);
        srv.halt(false);
    }

    static void testBlock(ServerLevel w, FakePlayer fp, String id, BlockPos pos) {
        String tag = id.substring(id.indexOf(':') + 1);
        Block block = BuiltInRegistries.BLOCK.get(Identifier.parse(id)).map(h -> h.value()).orElse(null);
        if (block == null) {
            check(false, tag + "_registered", "missing");
            return;
        }
        w.setBlock(pos, block.defaultBlockState(), 3);
        BlockEntity be = w.getBlockEntity(pos);
        check(be instanceof IHasGui, tag + "_placed", String.valueOf(be));
        if (!(be instanceof IHasGui gui)) {
            return;
        }
        ContainerBase<?> menu;
        try {
            menu = gui.createServerScreenHandler(7, (Player) fp);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL " + tag + "_menu_constructed " + t);
            return;
        }
        check(menu != null, tag + "_menu_constructed", menu == null ? "null" : menu.getClass().getName());
        if (menu == null) {
            return;
        }
        int armorSlots = 0;
        for (Slot s : menu.slots) {
            if (!(s instanceof SlotArmor)) {
                continue;
            }
            armorSlots++;
            EquipmentSlot es = equipmentSlotOf(s);
            ItemStack match = armorFor(es);
            ItemStack wrong = armorFor(es == EquipmentSlot.HEAD ? EquipmentSlot.FEET : EquipmentSlot.HEAD);
            ItemStack dirt = new ItemStack(Items.DIRT);
            boolean okMatch = s.mayPlace(match);
            boolean okWrong = s.mayPlace(wrong);
            boolean okDirt = s.mayPlace(dirt);
            check(okMatch, tag + "_slot" + armorSlots + "_accepts_" + es.getName() + "_armor", match + " -> " + okMatch);
            check(!okWrong, tag + "_slot" + armorSlots + "_rejects_other_armor", wrong + " -> " + okWrong);
            check(!okDirt, tag + "_slot" + armorSlots + "_rejects_dirt", "dirt -> " + okDirt);
        }
        check(armorSlots > 0, tag + "_has_slotarmor", "count=" + armorSlots);
        w.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
    }

    /** Reads the vanilla ArmorSlot private 'slot' field (inherited by IC2R 26.3.12 SlotArmor). */
    static EquipmentSlot equipmentSlotOf(Slot s) {
        Class<?> c = s.getClass();
        while (c != null) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField("slot");
                f.setAccessible(true);
                Object v = f.get(s);
                if (v instanceof EquipmentSlot es) {
                    return es;
                }
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable t) {
                break;
            }
            c = c.getSuperclass();
        }
        return EquipmentSlot.HEAD;
    }

    static ItemStack armorFor(EquipmentSlot es) {
        return switch (es) {
            case HEAD -> new ItemStack(Items.IRON_HELMET);
            case CHEST -> new ItemStack(Items.IRON_CHESTPLATE);
            case LEGS -> new ItemStack(Items.IRON_LEGGINGS);
            default -> new ItemStack(Items.IRON_BOOTS);
        };
    }
}
