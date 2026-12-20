package com.chonkzilla.chonkrecipes.quantum;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import me.kenny.ic2r.core.item.ElectricItemManager;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.waypoints.Waypoint;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registration for the Quantum Carved Pumpkin helmet and its component-copying recipe serializer. */
public final class QuantumPumpkin {
    private QuantumPumpkin() {
    }

    public static final DeferredItem<Item> QUANTUM_CARVED_PUMPKIN = ChonkRecipes.ITEMS.registerItem(
        "quantum_carved_pumpkin",
        props -> new QuantumCarvedPumpkinItem(props.stacksTo(1))
    );

    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, ChonkRecipes.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CopyComponentsShapelessRecipe>> COPY_COMPONENTS_SHAPELESS =
        RECIPE_SERIALIZERS.register("crafting_shapeless_copy_components", () -> CopyComponentsShapelessRecipe.SERIALIZER);

    public static void init(IEventBus modEventBus) {
        RECIPE_SERIALIZERS.register(modEventBus);
        modEventBus.addListener(QuantumPumpkin::modifyDefaultComponents);
    }

    /**
     * IC2R's armour constructor bakes the Quantum armour asset into EQUIPPABLE, which makes
     * HumanoidArmorLayer draw the helmet shell. Replace it with a carved-pumpkin-style head
     * equippable: no asset (CustomHeadLayer then draws the item's own 3D model on the head)
     * and no camera overlay (clear vision). Keep the Quantum equip sound.
     */
    static void modifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        event.modify(QUANTUM_CARVED_PUMPKIN, (components, context, item) -> {
            Equippable base = components.get(DataComponents.EQUIPPABLE);
            Equippable.Builder pumpkin = Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD);
            if (base != null) {
                pumpkin.setEquipSound(base.equipSound());
            }
            components.set(DataComponents.EQUIPPABLE, pumpkin.build());

            ItemAttributeModifiers attributes = components.get(DataComponents.ATTRIBUTE_MODIFIERS);
            if (attributes == null) {
                attributes = ItemAttributeModifiers.EMPTY;
            }
            // Same hidden -100% modifier the carved pumpkin carries (Waypoint.addHideAttribute).
            ItemAttributeModifiers.Builder merged = ItemAttributeModifiers.builder();
            for (ItemAttributeModifiers.Entry entry : attributes.modifiers()) {
                merged.add(entry.attribute(), entry.modifier(), entry.slot(), entry.display());
            }
            merged.add(
                Attributes.WAYPOINT_TRANSMIT_RANGE,
                Waypoint.WAYPOINT_TRANSMIT_RANGE_HIDE_MODIFIER,
                EquipmentSlotGroup.HEAD,
                ItemAttributeModifiers.Display.hidden()
            );
            components.set(DataComponents.ATTRIBUTE_MODIFIERS, merged.build());
        });
    }

    /** Combat tab: the empty and fully charged variants, like IC2R's own electric armour. */
    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        event.accept(QUANTUM_CARVED_PUMPKIN);
        event.accept(ElectricItemManager.getCharged(QUANTUM_CARVED_PUMPKIN.get(), Double.POSITIVE_INFINITY));
    }
}
