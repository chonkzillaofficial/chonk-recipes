package com.chonkzilla.chonkrecipes.test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import me.kenny.ic2r.api.item.ElectricItem;
import me.kenny.ic2r.api.item.IItemHudProvider;
import me.kenny.ic2r.core.item.armor.ItemArmorElectric;
import me.kenny.ic2r.core.item.armor.ItemArmorQuantumSuit;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * Dedicated-server checks for the Quantum Carved Pumpkin helmet, run from
 * {@link SophcoreLoadTest} (both runLoadTestSophcore and runLoadTestNoSophcore).
 */
final class QuantumPumpkinLoadTest {
    private QuantumPumpkinLoadTest() {
    }

    private static final Identifier ID = Identifier.parse("chonk_recipes:quantum_carved_pumpkin");

    /** Runs LivingEntity.detectEquipmentUpdates(), which applies worn-item attribute modifiers. */
    static void applyEquipment(FakePlayer fp) {
        try {
            var m = LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
            m.setAccessible(true);
            m.invoke(fp);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(Identifier.parse(id)).map(h -> h.value()).orElse(Items.AIR);
    }

    static void run(MinecraftServer srv) {
        ServerLevel w = srv.getLevel(Level.OVERWORLD);
        var holder = BuiltInRegistries.ITEM.get(ID);
        SophcoreLoadTest.check(holder.isPresent(), "quantum_pumpkin_registered", "");
        if (holder.isEmpty() || w == null) {
            return;
        }
        Item pumpkin = holder.get().value();
        Item helmet = item("ic2r:quantum_helmet");
        ItemStack stack = new ItemStack(pumpkin);
        ItemStack helmetStack = new ItemStack(helmet);

        SophcoreLoadTest.check(pumpkin instanceof ItemArmorQuantumSuit, "quantum_pumpkin_is_quantum_suit",
            "class=" + pumpkin.getClass().getName());
        SophcoreLoadTest.check(Language.getInstance().has("item.chonk_recipes.quantum_carved_pumpkin")
                && "Quantum Carved Pumpkin".equals(Language.getInstance().getOrDefault("item.chonk_recipes.quantum_carved_pumpkin")),
            "quantum_pumpkin_lang", Language.getInstance().getOrDefault("item.chonk_recipes.quantum_carved_pumpkin"));
        SophcoreLoadTest.check(stack.getMaxStackSize() == 1, "quantum_pumpkin_stacks_to_1", "max=" + stack.getMaxStackSize());

        // Equippable: head slot, no armour asset (cube drawn on head, no Quantum shell), no camera overlay (clear vision).
        Equippable eq = stack.get(DataComponents.EQUIPPABLE);
        Equippable helmetEq = helmetStack.get(DataComponents.EQUIPPABLE);
        SophcoreLoadTest.check(eq != null && eq.slot() == EquipmentSlot.HEAD, "quantum_pumpkin_equippable_head",
            "eq=" + eq);
        SophcoreLoadTest.check(eq != null && eq.assetId().isEmpty(), "quantum_pumpkin_no_armor_asset",
            "asset=" + (eq == null ? "null" : eq.assetId().toString()) + " helmetAsset=" + (helmetEq == null ? "null" : helmetEq.assetId().toString()));
        SophcoreLoadTest.check(eq != null && eq.cameraOverlay().isEmpty(), "quantum_pumpkin_no_camera_overlay",
            "overlay=" + (eq == null ? "null" : eq.cameraOverlay().toString()));
        ItemStack carved = new ItemStack(Items.CARVED_PUMPKIN);
        Equippable carvedEq = carved.get(DataComponents.EQUIPPABLE);
        SophcoreLoadTest.check(carvedEq != null && carvedEq.cameraOverlay().isPresent() && carvedEq.assetId().isEmpty(),
            "vanilla_carved_pumpkin_reference", "overlay=" + (carvedEq == null ? "null" : carvedEq.cameraOverlay().toString()));

        // Waypoint transmit range -100% (ADD_MULTIPLIED_TOTAL) on the head slot.
        List<String> waypoint = new ArrayList<>();
        boolean[] found = {false};
        stack.forEachModifier(EquipmentSlot.HEAD, (attribute, modifier) -> {
            if (attribute.is(Attributes.WAYPOINT_TRANSMIT_RANGE)) {
                waypoint.add(modifier.amount() + " " + modifier.operation());
                if (modifier.amount() == -1.0 && modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                    found[0] = true;
                }
            }
        });
        SophcoreLoadTest.check(found[0], "quantum_pumpkin_waypoint_transmit_minus_100pct", "modifiers=" + waypoint);
        // Quantum armour toughness kept from the helmet.
        List<String> toughnessPumpkin = new ArrayList<>();
        List<String> toughnessHelmet = new ArrayList<>();
        stack.forEachModifier(EquipmentSlot.HEAD, (a, m) -> {
            if (a.is(Attributes.ARMOR_TOUGHNESS)) toughnessPumpkin.add(m.amount() + "");
        });
        helmetStack.forEachModifier(EquipmentSlot.HEAD, (a, m) -> {
            if (a.is(Attributes.ARMOR_TOUGHNESS)) toughnessHelmet.add(m.amount() + "");
        });
        SophcoreLoadTest.check(toughnessPumpkin.equals(toughnessHelmet), "quantum_pumpkin_keeps_helmet_toughness",
            "pumpkin=" + toughnessPumpkin + " helmet=" + toughnessHelmet);

        // Enderman gaze disguise.
        SophcoreLoadTest.check(stack.is(ItemTags.GAZE_DISGUISE_EQUIPMENT), "quantum_pumpkin_in_gaze_disguise_tag", "");
        FakePlayer fp = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000053"), "chonk_qpumpkin"));
        fp.setItemSlot(EquipmentSlot.HEAD, stack.copy());
        boolean disguised = !LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM_FOR_TARGET.test(fp, null);
        fp.setItemSlot(EquipmentSlot.HEAD, helmetStack.copy());
        boolean helmetDisguised = !LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM_FOR_TARGET.test(fp, null);
        SophcoreLoadTest.check(disguised && !helmetDisguised, "quantum_pumpkin_gaze_disguise_when_worn",
            "pumpkin=" + disguised + " plainHelmet=" + helmetDisguised);

        // Worn waypoint attribute on the player.
        fp.setItemSlot(EquipmentSlot.HEAD, stack.copy());
        applyEquipment(fp); // FakePlayer.tick() is a no-op, so run the vanilla equipment-change pass directly
        double wornTransmit = fp.getAttributeValue(Attributes.WAYPOINT_TRANSMIT_RANGE);
        fp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        applyEquipment(fp);
        double bareTransmit = fp.getAttributeValue(Attributes.WAYPOINT_TRANSMIT_RANGE);
        fp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        applyEquipment(fp);
        double carvedTransmit = fp.getAttributeValue(Attributes.WAYPOINT_TRANSMIT_RANGE);
        fp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        applyEquipment(fp);
        SophcoreLoadTest.check(wornTransmit == 0.0 && carvedTransmit == 0.0 && bareTransmit > 0.0, "quantum_pumpkin_worn_hides_waypoint",
            "carvedPumpkin=" + carvedTransmit + " " +
            "worn=" + wornTransmit + " bare=" + bareTransmit);

        SophcoreLoadTest.check(stack.is(ItemTags.TRIMMABLE_ARMOR), "quantum_pumpkin_trimmable", "");

        // EU storage: same capacity / tier / transfer as the Quantum Helmet.
        boolean electric = pumpkin instanceof ItemArmorElectric;
        double maxP = ElectricItem.manager.getMaxCharge(stack);
        double maxH = ElectricItem.manager.getMaxCharge(helmetStack);
        SophcoreLoadTest.check(electric && maxP == maxH && maxP == 1.0E7, "quantum_pumpkin_eu_capacity_matches_helmet",
            "pumpkin=" + maxP + " helmet=" + maxH);
        if (electric) {
            ItemArmorElectric pe = (ItemArmorElectric) pumpkin;
            ItemArmorElectric he = (ItemArmorElectric) helmet;
            SophcoreLoadTest.check(pe.getTier(stack) == he.getTier(helmetStack) && pe.getTransferLimit(stack) == he.getTransferLimit(helmetStack)
                    && pe.getEnergyPerDamage() == he.getEnergyPerDamage()
                    && pe.getDamageAbsorptionRatio() == he.getDamageAbsorptionRatio(),
                "quantum_pumpkin_tier_transfer_absorption_match_helmet",
                "tier=" + pe.getTier(stack) + " transfer=" + pe.getTransferLimit(stack) + " euPerDamage=" + pe.getEnergyPerDamage());
        }

        // Charging (what IC2R chargers / MFSU / chargepads do: ElectricItem.manager.charge on an IElectricItem).
        ItemStack chargeP = new ItemStack(pumpkin);
        ItemStack chargeH = new ItemStack(helmet);
        double addedP = ElectricItem.manager.charge(chargeP, 500000.0, 4, false, false);
        double addedH = ElectricItem.manager.charge(chargeH, 500000.0, 4, false, false);
        SophcoreLoadTest.check(addedP > 0 && addedP == addedH && ElectricItem.manager.getCharge(chargeP) == ElectricItem.manager.getCharge(chargeH),
            "quantum_pumpkin_charges_like_helmet", "added pumpkin=" + addedP + " helmet=" + addedH);
        ElectricItem.manager.charge(chargeP, Double.POSITIVE_INFINITY, Integer.MAX_VALUE, true, false);
        SophcoreLoadTest.check(ElectricItem.manager.getCharge(chargeP) == maxP, "quantum_pumpkin_charges_to_full", "charge=" + ElectricItem.manager.getCharge(chargeP));

        // HUD: IC2R's armour HUD is drawn when the worn helmet is an IItemHudProvider that provides the HUD.
        boolean hud = pumpkin instanceof IItemHudProvider p && p.doesProvideHUD(chargeP);
        SophcoreLoadTest.check(hud, "quantum_pumpkin_provides_ic2r_hud", "");

        // Damage absorption drains EU identically to the Quantum Helmet.
        ItemStack dmgP = ElectricItem.manager.getCharge(chargeP) > 0 ? chargeP.copy() : new ItemStack(pumpkin);
        ItemStack dmgH = new ItemStack(helmet);
        ElectricItem.manager.charge(dmgP, Double.POSITIVE_INFINITY, Integer.MAX_VALUE, true, false);
        ElectricItem.manager.charge(dmgH, Double.POSITIVE_INFINITY, Integer.MAX_VALUE, true, false);
        fp.setItemSlot(EquipmentSlot.HEAD, dmgP);
        float leftP = ItemArmorElectric.damageArmor(fp, w.damageSources().generic(), 10.0F);
        double afterP = ElectricItem.manager.getCharge(fp.getItemBySlot(EquipmentSlot.HEAD));
        fp.setItemSlot(EquipmentSlot.HEAD, dmgH);
        float leftH = ItemArmorElectric.damageArmor(fp, w.damageSources().generic(), 10.0F);
        double afterH = ElectricItem.manager.getCharge(fp.getItemBySlot(EquipmentSlot.HEAD));
        SophcoreLoadTest.check(leftP == leftH && afterP == afterH && afterP < maxP, "quantum_pumpkin_damage_drains_eu_like_helmet",
            "remaining damage pumpkin=" + leftP + " helmet=" + leftH + " charge pumpkin=" + afterP + " helmet=" + afterH);
        fp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);

        // Recipe: shapeless quantum helmet + carved pumpkin + 2 carbon plates + advanced circuit, keeps components.
        var recipeHolder = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, ID));
        SophcoreLoadTest.check(recipeHolder.isPresent(), "quantum_pumpkin_recipe_present", "");
        ItemStack source = new ItemStack(helmet);
        ElectricItem.manager.charge(source, 4321000.0, Integer.MAX_VALUE, true, false);
        var ench = srv.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        source.enchant(ench.getOrThrow(Enchantments.PROTECTION), 3);
        source.set(DataComponents.CUSTOM_NAME, Component.literal("Sparky"));
        var mats = srv.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL);
        var pats = srv.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN);
        ArmorTrim trim = new ArmorTrim(mats.getOrThrow(TrimMaterials.REDSTONE), pats.getOrThrow(TrimPatterns.SENTRY));
        source.set(DataComponents.TRIM, trim);
        double sourceCharge = ElectricItem.manager.getCharge(source);

        CraftingInput input = CraftingInput.of(3, 2, List.of(
            source.copy(), new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(item("ic2r:carbon_plate")),
            new ItemStack(item("ic2r:advanced_circuit")), new ItemStack(item("ic2r:carbon_plate")), ItemStack.EMPTY));
        var match = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, w);
        ItemStack out = match.map(h -> (ItemStack) h.value().assemble(input)).orElse(ItemStack.EMPTY);
        SophcoreLoadTest.check(match.isPresent() && match.get().id().identifier().equals(ID) && out.is(pumpkin),
            "quantum_pumpkin_recipe_matches",
            "recipe=" + match.map(h -> h.id().identifier().toString()).orElse("none") + " out=" + out);
        SophcoreLoadTest.check(!out.isEmpty() && sourceCharge > 0 && ElectricItem.manager.getCharge(out) == sourceCharge,
            "quantum_pumpkin_recipe_preserves_eu_charge",
            "in=" + sourceCharge + " out=" + (out.isEmpty() ? -1 : ElectricItem.manager.getCharge(out)));
        SophcoreLoadTest.check(!out.isEmpty() && out.getEnchantments().equals(source.getEnchantments())
                && out.getEnchantments().getLevel(ench.getOrThrow(Enchantments.PROTECTION)) == 3,
            "quantum_pumpkin_recipe_preserves_enchantments", "ench=" + (out.isEmpty() ? "none" : out.getEnchantments().toString()));
        SophcoreLoadTest.check(!out.isEmpty() && Component.literal("Sparky").equals(out.get(DataComponents.CUSTOM_NAME)),
            "quantum_pumpkin_recipe_preserves_custom_name", "name=" + (out.isEmpty() ? "none" : String.valueOf(out.get(DataComponents.CUSTOM_NAME))));
        SophcoreLoadTest.check(!out.isEmpty() && trim.equals(out.get(DataComponents.TRIM)),
            "quantum_pumpkin_recipe_preserves_trim", "trim=" + (out.isEmpty() ? "none" : String.valueOf(out.get(DataComponents.TRIM))));
        Equippable outEq = out.isEmpty() ? null : out.get(DataComponents.EQUIPPABLE);
        SophcoreLoadTest.check(outEq != null && outEq.assetId().isEmpty() && outEq.cameraOverlay().isEmpty() && out.is(ItemTags.GAZE_DISGUISE_EQUIPMENT),
            "quantum_pumpkin_crafted_keeps_pumpkin_components", "eq=" + outEq);

        // Uncharged plain helmet gives an uncharged pumpkin; missing carved pumpkin does not match.
        CraftingInput plain = CraftingInput.of(3, 2, List.of(
            new ItemStack(helmet), new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(item("ic2r:carbon_plate")),
            new ItemStack(item("ic2r:advanced_circuit")), new ItemStack(item("ic2r:carbon_plate")), ItemStack.EMPTY));
        var plainMatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, plain, w);
        ItemStack plainOut = plainMatch.map(h -> (ItemStack) h.value().assemble(plain)).orElse(ItemStack.EMPTY);
        SophcoreLoadTest.check(plainOut.is(pumpkin) && ElectricItem.manager.getCharge(plainOut) == 0.0,
            "quantum_pumpkin_recipe_plain_helmet", "out=" + plainOut);
        CraftingInput missing = CraftingInput.of(3, 2, List.of(
            new ItemStack(helmet), new ItemStack(item("ic2r:carbon_plate")), new ItemStack(item("ic2r:carbon_plate")),
            new ItemStack(item("ic2r:advanced_circuit")), ItemStack.EMPTY, ItemStack.EMPTY));
        var missingMatch = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, missing, w);
        SophcoreLoadTest.check(missingMatch.isEmpty() || !missingMatch.get().id().identifier().equals(ID),
            "quantum_pumpkin_recipe_needs_carved_pumpkin", "recipe=" + missingMatch.map(h -> h.id().identifier().toString()).orElse("none"));

        // Creative tab: empty and fully charged variants in Combat, like IC2R's Quantum Helmet.
        CreativeModeTabs.tryRebuildTabContents(w.enabledFeatures(), true, srv.registryAccess());
        var combat = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(CreativeModeTabs.COMBAT);
        long pumpkinEntries = combat.getDisplayItems().stream().filter(s -> s.is(pumpkin)).count();
        long chargedEntries = combat.getDisplayItems().stream()
            .filter(s -> s.is(pumpkin) && ElectricItem.manager.getCharge(s) >= maxP).count();
        SophcoreLoadTest.check(pumpkinEntries >= 1 && chargedEntries >= 1, "quantum_pumpkin_in_combat_creative_tab",
            "entries=" + pumpkinEntries + " charged=" + chargedEntries);

        // Passive ability: underwater, the worn helmet refills air and spends EU, same as the Quantum Helmet.
        String[] breath = new String[2];
        Item[] which = {pumpkin, helmet};
        for (int i = 0; i < 2; i++) {
            ItemStack worn = new ItemStack(which[i]);
            ElectricItem.manager.charge(worn, Double.POSITIVE_INFINITY, Integer.MAX_VALUE, true, false);
            fp.setItemSlot(EquipmentSlot.HEAD, worn);
            fp.setAirSupply(100);
            fp.getItemBySlot(EquipmentSlot.HEAD).inventoryTick(w, fp, EquipmentSlot.HEAD);
            breath[i] = "air=" + fp.getAirSupply() + " charge=" + ElectricItem.manager.getCharge(fp.getItemBySlot(EquipmentSlot.HEAD));
        }
        fp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        fp.setAirSupply(fp.getMaxAirSupply());
        SophcoreLoadTest.check(breath[0].equals(breath[1]) && !breath[0].startsWith("air=100 "),
            "quantum_pumpkin_water_breathing_like_helmet", "pumpkin{" + breath[0] + "} helmet{" + breath[1] + "}");

        // Assets packaged in the jar / on the classpath.
        for (String path : List.of(
            "assets/chonk_recipes/items/quantum_carved_pumpkin.json",
            "assets/chonk_recipes/models/item/quantum_carved_pumpkin.json",
            "assets/chonk_recipes/textures/block/quantum_carved_pumpkin_front.png",
            "assets/chonk_recipes/textures/block/quantum_carved_pumpkin_side.png",
            "assets/chonk_recipes/textures/block/quantum_carved_pumpkin_top.png",
            "data/chonk_recipes/recipe/quantum_carved_pumpkin.json",
            "data/minecraft/tags/item/gaze_disguise_equipment.json")) {
            boolean present;
            try (InputStream in = QuantumPumpkinLoadTest.class.getClassLoader().getResourceAsStream(path)) {
                present = in != null && in.read() >= 0;
            } catch (Exception e) {
                present = false;
            }
            SophcoreLoadTest.check(present, "quantum_pumpkin_asset_" + path.substring(path.lastIndexOf('/') + 1), path);
        }
    }
}
