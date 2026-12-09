package com.chonkzilla.chonkrecipes.solar;

import java.util.EnumMap;
import java.util.Map;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the Advanced, Hybrid, Ultimate and Quantum solar panels (blocks, items, block entity, menu). */
public final class SolarPanels {
    private SolarPanels() {
    }

    public static final Map<SolarPanelTier, DeferredBlock<SolarPanelBlock>> BLOCKS = new EnumMap<>(SolarPanelTier.class);
    public static final Map<SolarPanelTier, DeferredItem<SolarPanelBlock.PanelItem>> ITEMS = new EnumMap<>(SolarPanelTier.class);

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ChonkRecipes.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> MENU =
        MENUS.register("solar_panel", () -> new MenuType<>(SolarPanelMenu::new, FeatureFlags.VANILLA_SET));

    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> BLOCK_ENTITY;

    public static void init(DeferredRegister.Blocks blocks, DeferredRegister.Items items,
            DeferredRegister<BlockEntityType<?>> blockEntities, IEventBus modEventBus) {
        for (SolarPanelTier tier : SolarPanelTier.values()) {
            DeferredBlock<SolarPanelBlock> block = blocks.registerBlock(
                tier.id,
                props -> new SolarPanelBlock(tier, props),
                props -> props.mapColor(MapColor.COLOR_BLUE)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
            );
            BLOCKS.put(tier, block);
            ITEMS.put(tier, items.registerItem(tier.id, props -> new SolarPanelBlock.PanelItem(block.get(), props.useBlockDescriptionPrefix())));
        }
        BLOCK_ENTITY = blockEntities.register("solar_panel", () -> new BlockEntityType<>(
            SolarPanelBlockEntity::new,
            BLOCKS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)
        ));
        MENUS.register(modEventBus);
    }
}
