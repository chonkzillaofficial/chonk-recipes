package com.chonkzilla.chonkrecipes;

import com.chonkzilla.chonkrecipes.block.ExperienceStillBlock;
import com.chonkzilla.chonkrecipes.block.ExperienceStillBlockEntity;
import com.chonkzilla.chonkrecipes.block.RainCollectorBlock;
import com.chonkzilla.chonkrecipes.block.RainCollectorBlockEntity;
import com.chonkzilla.chonkrecipes.flashlight.FlashlightUpgrades;
import com.chonkzilla.chonkrecipes.item.ChonkWrenchEvents;
import com.chonkzilla.chonkrecipes.item.ChonkWrenchItem;
import com.chonkzilla.chonkrecipes.item.ElectricChonkWrenchItem;
import com.chonkzilla.chonkrecipes.quarry.ExperienceStillEvents;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ChonkRecipes.MODID)
public class ChonkRecipes {
    public static final String MODID = "chonk_recipes";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredBlock<RainCollectorBlock> RAIN_COLLECTOR = BLOCKS.registerBlock(
        "rain_collector",
        RainCollectorBlock::new,
        props -> props.mapColor(MapColor.METAL)
            .strength(2.0F)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()
            .noOcclusion()
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RainCollectorBlockEntity>> RAIN_COLLECTOR_BE =
        BLOCK_ENTITY_TYPES.register("rain_collector", () -> new BlockEntityType<>(RainCollectorBlockEntity::new, RAIN_COLLECTOR.get()));

    public static final DeferredItem<BlockItem> RAIN_COLLECTOR_ITEM = ITEMS.registerSimpleBlockItem(RAIN_COLLECTOR);

    public static final DeferredBlock<Block> FLINT_BLOCK = BLOCKS.registerBlock(
        "flint_block",
        Block::new,
        props -> props.mapColor(MapColor.COLOR_GRAY)
            .strength(2.0F, 6.0F)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()
    );

    public static final DeferredItem<BlockItem> FLINT_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(FLINT_BLOCK);

    /** Registered only when sophisticatedcore is present (the XP fluid comes from that mod). */
    public static DeferredBlock<ExperienceStillBlock> EXPERIENCE_STILL;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<ExperienceStillBlockEntity>> EXPERIENCE_STILL_BE;
    public static DeferredItem<BlockItem> EXPERIENCE_STILL_ITEM;


    public static final DeferredItem<net.minecraft.world.item.Item> CINNABAR_DUST = ITEMS.registerSimpleItem("cinnabar_dust");

    public static final DeferredItem<net.minecraft.world.item.Item> DEEPSLATE_DUST = ITEMS.registerSimpleItem("deepslate_dust");

    public static final DeferredItem<Item> CHONK_WRENCH = ITEMS.registerItem(
        "chonk_wrench",
        props -> ChonkWrenchItem.create(
            props.stacksTo(1)
                .durability(ChonkWrenchItem.DURABILITY)
                .enchantable(ChonkWrenchItem.ENCHANTMENT_VALUE)
        )
    );

    public static final DeferredItem<Item> ELECTRIC_CHONK_WRENCH = ITEMS.registerItem(
        "electric_chonk_wrench",
        props -> ElectricChonkWrenchItem.create(props.stacksTo(1))
    );

    public ChonkRecipes(IEventBus modEventBus, ModContainer modContainer) {
        if (ModList.get().isLoaded("sophisticatedbackpacks")) {
            FlashlightUpgrades.registerItems(ITEMS);
        }
        // Soft dependency: skip Experience Still entirely if the XP fluid mod is missing.
        if (ModList.get().isLoaded("sophisticatedcore")) {
            EXPERIENCE_STILL = BLOCKS.registerBlock(
                "experience_still",
                ExperienceStillBlock::new,
                props -> props.mapColor(MapColor.METAL)
                    .strength(2.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .lightLevel(state -> state.hasProperty(ExperienceStillBlock.LEVEL) ? state.getValue(ExperienceStillBlock.LEVEL) : 0)
            );
            EXPERIENCE_STILL_BE = BLOCK_ENTITY_TYPES.register(
                "experience_still",
                () -> new BlockEntityType<>(ExperienceStillBlockEntity::new, EXPERIENCE_STILL.get())
            );
            EXPERIENCE_STILL_ITEM = ITEMS.registerSimpleBlockItem(EXPERIENCE_STILL);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ExperienceStillEvents::onBlockDrops);
        }
        // Soft dependency: the Obsidian Diamond Pipe is a BuildCraft pipe, so only touch BuildCraft classes when it is here.
        if (ModList.get().isLoaded("buildcrafttransport")) {
            com.chonkzilla.chonkrecipes.bc.ObsidianDiamondPipes.init(modEventBus);
            com.chonkzilla.chonkrecipes.bc.EngineeredPipes.init(modEventBus);
            com.chonkzilla.chonkrecipes.bc.PipeUtilities.init(modEventBus);
            if (FMLEnvironment.getDist() == Dist.CLIENT) {
                modEventBus.addListener(com.chonkzilla.chonkrecipes.bc.ObsidianDiamondClient::registerScreens);
            }
        }
        // Soft dependency: Reactor Link and Nuclear Terminal require Applied Energistics 2.
        if (ModList.get().isLoaded("ae2")) {
            com.chonkzilla.chonkrecipes.ae2.NuclearAe2.init(modEventBus);
        }
        com.chonkzilla.chonkrecipes.quantum.QuantumPumpkin.init(modEventBus);
        com.chonkzilla.chonkrecipes.block.ReinforcedBlocks.init(BLOCKS, ITEMS);
        com.chonkzilla.chonkrecipes.solar.SolarPanels.init(BLOCKS, ITEMS, BLOCK_ENTITY_TYPES, modEventBus);
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            modEventBus.addListener(com.chonkzilla.chonkrecipes.client.SolarPanelClient::registerScreens);
        }
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            com.chonkzilla.chonkrecipes.client.TooltipLineBreaks.registerClient();
        }
        BLOCKS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload::register);
        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(this::registerCapabilities);
        NeoForge.EVENT_BUS.addListener(ChonkWrenchEvents::onBreakBlock);
        // Client-only hook: do not class-load lighting code on a dedicated server.
        if (ModList.get().isLoaded("sophisticatedbackpacks") && FMLEnvironment.getDist() == Dist.CLIENT) {
            FlashlightUpgrades.registerClient();
        }
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, RAIN_COLLECTOR_BE.get(), (be, side) -> be.getFluidHandler());
        if (EXPERIENCE_STILL_BE != null) {
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, EXPERIENCE_STILL_BE.get(), (be, side) -> be.getFluidHandler());
        }
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(FLINT_BLOCK_ITEM);
            com.chonkzilla.chonkrecipes.block.ReinforcedBlocks.ITEMS.values().forEach(event::accept);
        }
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(RAIN_COLLECTOR_ITEM);
            com.chonkzilla.chonkrecipes.solar.SolarPanels.ITEMS.values().forEach(event::accept);
            if (EXPERIENCE_STILL_ITEM != null) {
                event.accept(EXPERIENCE_STILL_ITEM);
            }
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(CHONK_WRENCH);
            ElectricChonkWrenchItem.addCreative(event);
        }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            com.chonkzilla.chonkrecipes.quantum.QuantumPumpkin.addCreative(event);
        }
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(CINNABAR_DUST);
            event.accept(DEEPSLATE_DUST);
            // Short-circuit so FlashlightUpgrades (and therefore Sophisticated Backpacks)
            // is never class-loaded when that mod is absent.
            if (ModList.get().isLoaded("sophisticatedbackpacks") && FlashlightUpgrades.FLASHLIGHT_UPGRADE != null) {
                event.accept(FlashlightUpgrades.FLASHLIGHT_UPGRADE);
                if (FlashlightUpgrades.ADVANCED_FLASHLIGHT_UPGRADE != null) {
                    event.accept(FlashlightUpgrades.ADVANCED_FLASHLIGHT_UPGRADE);
                }
            }
        }
    }
}
